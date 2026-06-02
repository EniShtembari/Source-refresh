package al.facilization.diffchecker.retrofit.service;

import al.facilization.diffchecker.dto.SourceDeltaResponse;
import al.facilization.diffchecker.retrofit.config.SilentOdtConfig;
import al.facilization.diffchecker.retrofit.dto.*;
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
import java.util.stream.Stream;

import static al.facilization.diffchecker.retrofit.service.OdtPropertiesService.winPath;

/**
 * Orchestrates the two retrofit steps that follow the DiffChecker comparison:
 * REFRESH (RADXML upgrade) and BULKGENERATION (artifact generation), by driving
 * the bundled Oracle SilentODT tool.
 */
@Service
public class RetrofitService {

    private static final Logger log = LoggerFactory.getLogger(RetrofitService.class);

    private final SilentOdtConfig config;
    private final OdtPropertiesService props;
    private final SilentOdtRunner runner;

    public RetrofitService(SilentOdtConfig config, OdtPropertiesService props, SilentOdtRunner runner) {
        this.config = config;
        this.props = props;
        this.runner = runner;
    }

    // ==================================================================
    // REFRESH
    // ==================================================================

    /** Refresh driven by manual folder/list inputs. */
    public SilentOdtRunResult runRefresh(RefreshForm form) {
        SilentOdtRunResult result = new SilentOdtRunResult();
        result.setOperation("REFRESH");
        try {
            Path dest = prepareDest(form.getDestPath(), "Destination path (refreshed files)");
            String srcList = resolveList(form.getSrcFileList(), form.getSrcFolder(), dest, "srcFiles.txt");
            String baseList = resolveList(form.getBaseFileList(), form.getBaseFolder(), dest, "baseFiles.txt");
            requireText(srcList, "Source list file (or source folder)");
            requireText(baseList, "Base list file (or base folder)");
            executeRefresh(form, dest, srcList, baseList, result);
            return result;
        } catch (Exception e) {
            return fail(result, e);
        }
    }

    /**
     * Refresh driven by the comparison result: only the EQUAL RADXML files are
     * written into srcFiles.txt / baseFiles.txt under the destination, then refreshed.
     */
    public SilentOdtRunResult runRefreshFromComparison(RefreshForm form, List<SourceDeltaResponse> comparison) {
        SilentOdtRunResult result = new SilentOdtRunResult();
        result.setOperation("REFRESH");
        try {
            Path dest = prepareDest(form.getDestPath(), "Destination path (refreshed files)");

            List<String> srcFiles = new ArrayList<>();
            List<String> baseFiles = new ArrayList<>();
            collectEqualRadxml(comparison, srcFiles, baseFiles);
            if (srcFiles.isEmpty()) {
                throw new IllegalArgumentException(
                        "No EQUAL RADXML (*.xml) files found in the last comparison. "
                      + "Run a comparison that includes the RADXML directory first.");
            }

            Path srcList = dest.resolve("srcFiles.txt");
            Path baseList = dest.resolve("baseFiles.txt");
            props.writeLines(srcList, srcFiles);
            props.writeLines(baseList, baseFiles);
            result.getNotes().add("Built srcFiles.txt (" + srcFiles.size()
                    + ") and baseFiles.txt (" + baseFiles.size()
                    + ") from the EQUAL RADXML matches of the last comparison.");

            executeRefresh(form, dest, srcList.toString(), baseList.toString(), result);
            return result;
        } catch (Exception e) {
            return fail(result, e);
        }
    }

    private void executeRefresh(RefreshForm form, Path dest, String srcList, String baseList,
                                SilentOdtRunResult result) {
        String encryptedLogin = applyCredentials(form.getCredentials(), result);

        List<String> op = new ArrayList<>();
        op.add("3.operation=REFRESH");
        op.add("3.refreshType=" + form.getRefreshType());
        op.add("3.srcFileList=" + winPath(srcList));
        op.add("3.baseFileList=" + winPath(baseList));
        op.add("3.srcRelType=" + form.getSrcRelType());
        op.add("3.baseRelType=" + form.getBaseRelType());
        op.add("3.destpath=" + winPath(form.getDestPath()));

        writeOperations(form.getCredentials(), encryptedLogin, op);
        execute(result, dest);
    }

    /**
     * Collect the distinct source (custom) and base (kernel) absolute paths of every
     * EQUAL match that is a RADXML (*.xml) file, preserving order and de-duplicating.
     */
    private void collectEqualRadxml(List<SourceDeltaResponse> comparison,
                                    List<String> srcFiles, List<String> baseFiles) {
        java.util.Set<String> seenSrc = new java.util.LinkedHashSet<>();
        java.util.Set<String> seenBase = new java.util.LinkedHashSet<>();
        if (comparison == null) return;
        for (SourceDeltaResponse block : comparison) {
            if (block.getMatches() == null) continue;
            for (var m : block.getMatches()) {
                if (!"EQUAL".equals(m.getStatus())) continue;
                String src = m.getSourceAbsolute();
                String base = m.getBaseAbsolute();
                if (!isXml(src) || !isXml(base)) continue;
                seenSrc.add(src);
                seenBase.add(base);
            }
        }
        srcFiles.addAll(seenSrc);
        baseFiles.addAll(seenBase);
    }

    private static boolean isXml(String path) {
        return path != null && path.toLowerCase().endsWith(".xml");
    }

    private Path prepareDest(String destPath, String label) throws IOException {
        requireText(destPath, label);
        Path dest = Paths.get(destPath);
        Files.createDirectories(dest);
        return dest;
    }

    // ==================================================================
    // BULKGENERATION
    // ==================================================================

    public SilentOdtRunResult runBulkGenerate(BulkGenerateForm form) {
        SilentOdtRunResult result = new SilentOdtRunResult();
        result.setOperation("BULKGENERATION");
        try {
            Path dest = prepareDest(form.getDestPath(), "Destination path (generated files)");

            String encryptedLogin = applyCredentials(form.getCredentials(), result);

            List<String> op = new ArrayList<>();
            op.add("3.operation=BULKGENERATION");

            // radxmlListFile takes precedence over srcPath (per the tool's own rule).
            String radxmlList = form.getRadxmlListFile();
            if (form.usesRadxmlFolder()) {
                Path folder = Paths.get(form.getRadxmlFolder());
                Path listFile = dest.resolve("radxmlList.txt");
                int n = props.writeXmlFileList(folder, listFile);
                result.getNotes().add("Built radxmlList.txt with " + n + " RADXML path(s) from " + folder);
                radxmlList = listFile.toString();
            }

            if (StringUtils.hasText(radxmlList)) {
                op.add("3.radxmlListFile=" + winPath(radxmlList));
            } else if (form.usesSrcPath()) {
                op.add("3.srcPath=" + winPath(form.getSrcPath()));
            } else {
                throw new IllegalArgumentException(
                        "Provide a RADXML list file, a RADXML folder, or a source path for bulk generation.");
            }

            op.add("3.fileType=" + form.getFileType());
            op.add("3.destpath=" + winPath(form.getDestPath()));
            op.add("3.gen=" + form.getGen());

            writeOperations(form.getCredentials(), encryptedLogin, op);
            execute(result, dest);
            return result;
        } catch (Exception e) {
            return fail(result, e);
        }
    }

    // ==================================================================
    // Shared helpers
    // ==================================================================

    /** Use an explicit list file if given; otherwise scan a folder into {@code dest/defaultName}. */
    private String resolveList(String explicitList, String folder, Path dest, String defaultName) {
        if (StringUtils.hasText(explicitList)) {
            return explicitList;
        }
        if (StringUtils.hasText(folder)) {
            Path listFile = dest.resolve(defaultName);
            props.writeXmlFileList(Paths.get(folder), listFile);
            return listFile.toString();
        }
        return null;
    }

    /**
     * Encrypt any supplied plaintext secrets and patch them into SilentOdt.properties.
     * Nothing is logged in plaintext.
     *
     * @return the encrypted RADTOOL login password if one was supplied, else {@code null}
     *         (in which case the existing LOGIN password is reused).
     */
    private String applyCredentials(CredentialOverride cred, SilentOdtRunResult result) {
        if (cred == null || (!cred.needsEncryption() && !StringUtils.hasText(cred.getDbUser()))) {
            return null; // reuse everything already configured
        }
        Map<String, String> patch = new LinkedHashMap<>();
        String encryptedLogin = null;

        if (StringUtils.hasText(cred.getDbUser())) {
            patch.put("OdtDbUser", cred.getDbUser());
        }

        if (cred.needsEncryption()) {
            String symKey = StringUtils.hasText(cred.getSymmetricKey())
                    ? cred.getSymmetricKey() : props.currentSymmetricKey();
            SilentOdtRunner.Encrypted enc = runner.encrypt(
                    symKey, cred.getDbPassword(), cred.getJdbcUrl(), cred.getRadtoolPassword());

            if (cred.hasDbPassword()) patch.put("OdtDbPassword", enc.dbPassword());
            if (cred.hasJdbcUrl())    patch.put("OdtJdbcUrl", enc.dbUrl());
            if (StringUtils.hasText(cred.getSymmetricKey())) patch.put("SymetricKey", symKey);
            if (cred.hasRadtoolPass()) encryptedLogin = enc.loginPassword();

            result.getNotes().add("Encrypted supplied credential(s) with the bundled encryptor; "
                    + "only ciphertext was written to SilentOdt.properties.");
        }

        if (!patch.isEmpty()) {
            props.patchSilentOdtProperties(patch);
        }
        return encryptedLogin;
    }

    /** Build the LOGIN + SETRELEASE blocks, inheriting existing values unless overridden. */
    private void writeOperations(CredentialOverride cred, String encryptedLoginPassword,
                                 List<String> operationLines) {
        String loginUser = pickOrExisting(cred == null ? null : cred.getRadtoolUser(),
                "1.userId", "RADTOOL");
        String loginPass = StringUtils.hasText(encryptedLoginPassword)
                ? encryptedLoginPassword
                : orDefault(props.readOperationValue("1.password"), "");
        String relCode = pickOrExisting(cred == null ? null : cred.getRelCode(), "2.relCode", "DEFAULT");
        String envCode = pickOrExisting(cred == null ? null : cred.getEnvCode(), "2.envCode", "DEFAULT");
        String langCode = pickOrExisting(cred == null ? null : cred.getLangCode(), "2.langCode", "ENG");

        props.writeOperations(loginUser, loginPass, relCode, envCode, langCode, operationLines);
    }

    private String pickOrExisting(String override, String existingKey, String fallback) {
        if (StringUtils.hasText(override)) return override;
        return orDefault(props.readOperationValue(existingKey), fallback);
    }

    private void execute(SilentOdtRunResult result, Path dest) {
        result.setDestPath(dest.toString());
        result.setCommand(runner.sanitisedCommand());

        SilentOdtRunner.ProcessResult pr = runner.runSilentOdt();
        result.setExitCode(pr.exitCode());
        result.setConsoleOutput(pr.output());

        if (pr.timedOut()) {
            result.setSuccess(false);
            result.setError("SilentODT timed out after " + config.getTimeoutSeconds() + "s and was terminated.");
        } else {
            // The tool exits 0 even when partially failing; treat non-zero as failure
            // and let the operator read the console/log for the detail.
            result.setSuccess(pr.exitCode() == 0);
        }

        result.setLogTail(tailLogFile());
        result.setGeneratedFiles(listGenerated(dest));
    }

    private SilentOdtRunResult fail(SilentOdtRunResult result, Exception e) {
        log.error("Retrofit {} failed: {}", result.getOperation(), e.getMessage(), e);
        result.setSuccess(false);
        result.setError(e.getMessage());
        return result;
    }

    /** Best-effort tail of the SilentODT log file referenced by SilentOdt.properties. */
    private String tailLogFile() {
        try {
            String logPath = readLogPath();
            if (!StringUtils.hasText(logPath)) return null;
            Path log = Paths.get(logPath.replace("\\\\", "\\"));
            if (!Files.isRegularFile(log)) return null;
            List<String> all = Files.readAllLines(log, StandardCharsets.UTF_8);
            int from = Math.max(0, all.size() - 60);
            return String.join(System.lineSeparator(), all.subList(from, all.size()));
        } catch (Exception e) {
            log.debug("Could not tail log file: {}", e.getMessage());
            return null;
        }
    }

    private String readLogPath() throws IOException {
        for (String line : Files.readAllLines(props.silentOdtPropertiesFile(), StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (t.startsWith("logpath") && t.contains("=")) {
                return t.substring(t.indexOf('=') + 1).trim();
            }
        }
        return null;
    }

    private List<String> listGenerated(Path dest) {
        List<String> files = new ArrayList<>();
        if (!Files.isDirectory(dest)) return files;
        try (Stream<Path> walk = Files.walk(dest)) {
            walk.filter(Files::isRegularFile)
                .limit(500)
                .forEach(p -> files.add(dest.relativize(p).toString()));
        } catch (IOException e) {
            log.debug("Could not list generated files under {}: {}", dest, e.getMessage());
        }
        return files;
    }

    private static void requireText(String value, String label) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(label + " is required.");
        }
    }

    private static String orDefault(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }
}
