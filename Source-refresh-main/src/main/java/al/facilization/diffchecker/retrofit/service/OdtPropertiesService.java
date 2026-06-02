package al.facilization.diffchecker.retrofit.service;

import al.facilization.diffchecker.retrofit.config.SilentOdtConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Reads and rewrites the two SilentODT configuration files
 * ({@code resource/SilentOdt.properties} and {@code resource/ODTOperations.properties})
 * and builds the {@code *.txt} RADXML list files the tool consumes.
 *
 * <p>Paths are written with doubled backslashes so {@code java.util.Properties}
 * (used by the tool) reads them back as single backslashes on Windows.
 */
@Service
public class OdtPropertiesService {

    private static final Logger log = LoggerFactory.getLogger(OdtPropertiesService.class);

    private final SilentOdtConfig config;

    public OdtPropertiesService(SilentOdtConfig config) {
        this.config = config;
    }

    public Path home() {
        if (!StringUtils.hasText(config.getHome())) {
            throw new IllegalStateException("silentodt.home is not configured in application.properties");
        }
        Path home = Paths.get(config.getHome());
        if (!Files.isDirectory(home)) {
            throw new IllegalStateException("silentodt.home does not exist: " + home);
        }
        return home;
    }

    public Path resourceDir() {
        return home().resolve("resource");
    }

    public Path silentOdtPropertiesFile() {
        return resourceDir().resolve("SilentOdt.properties");
    }

    public Path operationsPropertiesFile() {
        return resourceDir().resolve("ODTOperations.properties");
    }

    // ------------------------------------------------------------------
    // File-list generation (replicates GenerateFileList.bat)
    // ------------------------------------------------------------------

    /**
     * Walk {@code folder} for *.xml files and write their absolute paths
     * (one per line) into {@code listFile}. Returns the number of entries.
     */
    public int writeXmlFileList(Path folder, Path listFile) {
        if (!Files.isDirectory(folder)) {
            throw new IllegalArgumentException("Folder does not exist: " + folder);
        }
        List<String> lines = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(folder)) {
            walk.filter(Files::isRegularFile)
                .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".xml"))
                .forEach(p -> lines.add(p.toAbsolutePath().toString()));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed scanning " + folder + " for *.xml", e);
        }
        writeLines(listFile, lines);
        log.info("Wrote {} RADXML path(s) to {}", lines.size(), listFile);
        return lines.size();
    }

    public void writeLines(Path file, List<String> lines) {
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.write(file, lines, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed writing " + file, e);
        }
    }

    // ------------------------------------------------------------------
    // SilentOdt.properties: read existing values / patch single keys
    // ------------------------------------------------------------------

    /** Read the {@code SymetricKey} currently configured; defaults to oraclefinancials. */
    public String currentSymmetricKey() {
        String v = readSimpleValue(silentOdtPropertiesFile(), "SymetricKey");
        return StringUtils.hasText(v) ? v : "oraclefinancials";
    }

    /**
     * Patch one or more {@code key=value} pairs in SilentOdt.properties in place,
     * preserving comments, ordering and all other lines.
     */
    public void patchSilentOdtProperties(Map<String, String> updates) {
        patchKeyValueFile(silentOdtPropertiesFile(), updates);
    }

    private String readSimpleValue(Path file, String key) {
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (trimmed.startsWith("#") || !trimmed.contains("=")) continue;
                int eq = trimmed.indexOf('=');
                if (trimmed.substring(0, eq).trim().equals(key)) {
                    return trimmed.substring(eq + 1).trim();
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed reading " + file, e);
        }
        return null;
    }

    /** Read a numbered operations key such as {@code 1.password} or {@code 2.relCode}. */
    public String readOperationValue(String key) {
        String v = readSimpleValue(operationsPropertiesFile(), key);
        return v == null ? null : v;
    }

    private void patchKeyValueFile(Path file, Map<String, String> updates) {
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            List<String> out = new ArrayList<>(lines.size());
            Map<String, Boolean> applied = new LinkedHashMap<>();
            updates.keySet().forEach(k -> applied.put(k, false));

            Pattern kv = Pattern.compile("^(\\s*)([^#=\\s][^=]*?)(\\s*)=(.*)$");
            for (String line : lines) {
                Matcher m = kv.matcher(line);
                if (m.matches()) {
                    String key = m.group(2).trim();
                    if (updates.containsKey(key)) {
                        out.add(m.group(1) + key + "=" + updates.get(key));
                        applied.put(key, true);
                        continue;
                    }
                }
                out.add(line);
            }
            // Append any keys that were not present.
            applied.forEach((k, done) -> {
                if (!done) out.add(k + "=" + updates.get(k));
            });

            Files.write(file, out, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            log.info("Patched {} key(s) in {}", updates.size(), file.getFileName());
        } catch (IOException e) {
            throw new UncheckedIOException("Failed patching " + file, e);
        }
    }

    // ------------------------------------------------------------------
    // ODTOperations.properties: generate a fresh operation sequence
    // ------------------------------------------------------------------

    /** Convert a path string to the doubled-backslash form expected on disk. */
    public static String winPath(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "/").replace("/", "\\\\");
    }

    /**
     * Write an ODTOperations.properties containing LOGIN, SETRELEASE and the given
     * operation block (REFRESH or BULKGENERATION). LOGIN credentials and SETRELEASE
     * release codes are inherited from the existing file unless overridden in {@code login}/{@code release}.
     */
    public void writeOperations(String loginUser, String loginPassword,
                                String relCode, String envCode, String langCode,
                                List<String> operationLines) {
        List<String> out = new ArrayList<>();
        out.add("####### Generated by DiffChecker retrofit automation #######");
        out.add("####### Operations run in sequence; LOGIN must be first.   #######");
        out.add("");
        out.add("1.operation=LOGIN");
        out.add("1.userId=" + loginUser);
        out.add("1.password=" + loginPassword);
        out.add("");
        out.add("2.operation=SETRELEASE");
        out.add("2.relCode=" + relCode);
        out.add("2.envCode=" + envCode);
        out.add("2.langCode=" + langCode);
        out.add("");
        out.addAll(operationLines);
        out.add("");
        writeLines(operationsPropertiesFile(), out);
        log.info("Wrote ODTOperations.properties with operation block ({} lines)", operationLines.size());
    }
}
