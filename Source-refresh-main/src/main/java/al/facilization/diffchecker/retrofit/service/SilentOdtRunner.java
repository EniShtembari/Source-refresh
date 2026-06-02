package al.facilization.diffchecker.retrofit.service;

import al.facilization.diffchecker.retrofit.config.SilentOdtConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Low-level launcher for the bundled SilentODT classes. Runs the JVM directly
 * against {@code lib/*} (and tools.jar when present) rather than the brittle
 * silentodt.bat, which derives JAVA_HOME from a possibly-stale property.
 */
@Service
public class SilentOdtRunner {

    private static final Logger log = LoggerFactory.getLogger(SilentOdtRunner.class);

    private final SilentOdtConfig config;
    private final OdtPropertiesService props;

    public SilentOdtRunner(SilentOdtConfig config, OdtPropertiesService props) {
        this.config = config;
        this.props = props;
    }

    /** Holds the ciphertext produced by SilentODTEncryptDecrypt. */
    public record Encrypted(String dbPassword, String dbUrl, String loginPassword) {}

    private String javaExecutable() {
        if (StringUtils.hasText(config.getJavaHome())) {
            Path candidate = Paths.get(config.getJavaHome(), "bin", "java.exe");
            if (Files.exists(candidate)) return candidate.toString();
            candidate = Paths.get(config.getJavaHome(), "bin", "java");
            if (Files.exists(candidate)) return candidate.toString();
            log.warn("silentodt.java-home set but no java found under it; falling back to JVM java");
        }
        String javaHome = System.getProperty("java.home");
        Path win = Paths.get(javaHome, "bin", "java.exe");
        if (Files.exists(win)) return win.toString();
        return Paths.get(javaHome, "bin", "java").toString();
    }

    private String classpath() {
        Path home = props.home();
        StringBuilder cp = new StringBuilder();
        // The "*" classpath wildcard must be appended as text — Path.resolve("*")
        // throws InvalidPathException on Windows ('*' is an illegal path char).
        cp.append(home.resolve("lib").toString()).append(File.separator).append('*');
        String configuredJavaHome = StringUtils.hasText(config.getJavaHome())
                ? config.getJavaHome() : System.getProperty("java.home");
        Path toolsJar = Paths.get(configuredJavaHome, "lib", "tools.jar");
        if (Files.exists(toolsJar)) {
            cp.append(File.pathSeparator).append(toolsJar);
        }
        return cp.toString();
    }

    /**
     * Encrypt the given plaintext secrets using the tool's own encryptor.
     * Any null/blank input is passed as a single space placeholder; only the
     * outputs the caller asked for should be used.
     */
    public Encrypted encrypt(String symmetricKey, String dbPassword, String dbUrl, String loginPassword) {
        List<String> cmd = new ArrayList<>();
        cmd.add(javaExecutable());
        cmd.add("-cp");
        cmd.add(classpath());
        cmd.add(config.getEncryptClass());
        cmd.add(orSpace(symmetricKey));
        cmd.add(orSpace(dbPassword));
        cmd.add(orSpace(dbUrl));
        cmd.add(orSpace(loginPassword));

        ProcessResult r = exec(cmd, props.home());
        if (r.exitCode != 0) {
            throw new IllegalStateException("Credential encryption failed (exit " + r.exitCode + "). "
                    + "Check that lib/*.jar and a JDK 1.8 are available.");
        }
        String dbPass = extract(r.output, "Encrypted DB Password Value:");
        String url    = extract(r.output, "Encrypted DB URL Value:");
        String login  = extract(r.output, "Encrypted ODT Login Password Value:");
        return new Encrypted(dbPass, url, login);
    }

    /** Run {@code SilentOdt} against the current resource/*.properties. */
    public ProcessResult runSilentOdt() {
        List<String> cmd = new ArrayList<>();
        cmd.add(javaExecutable());
        cmd.add("-cp");
        cmd.add(classpath());
        cmd.add(config.getMainClass());
        return exec(cmd, props.home());
    }

    public String sanitisedCommand() {
        return javaExecutable() + " -cp \"" + classpath() + "\" " + config.getMainClass()
                + "   (cwd: " + props.home() + ")";
    }

    // ------------------------------------------------------------------

    private static String orSpace(String s) {
        return StringUtils.hasText(s) ? s : " ";
    }

    private static String extract(String output, String marker) {
        for (String line : output.split("\\R")) {
            int idx = line.indexOf(marker);
            if (idx >= 0) {
                return line.substring(idx + marker.length()).trim();
            }
        }
        throw new IllegalStateException("Encryptor output did not contain expected line: " + marker);
    }

    public record ProcessResult(int exitCode, String output, boolean timedOut) {}

    private ProcessResult exec(List<String> command, Path workingDir) {
        log.info("Running: {} (cwd={})", String.join(" ", command), workingDir);
        ProcessBuilder pb = new ProcessBuilder(command)
                .directory(workingDir.toFile())
                .redirectErrorStream(true);
        StringBuilder sb = new StringBuilder();
        try {
            Process p = pb.start();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append(System.lineSeparator());
                }
            }
            boolean finished = p.waitFor(config.getTimeoutSeconds(), TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                return new ProcessResult(-1, sb.toString(), true);
            }
            return new ProcessResult(p.exitValue(), sb.toString(), false);
        } catch (IOException e) {
            throw new IllegalStateException("Could not start SilentODT process: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for SilentODT", e);
        }
    }
}
