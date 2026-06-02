package al.facilization.diffchecker.retrofit.dto;

import lombok.Data;
import org.springframework.util.StringUtils;

/**
 * Inputs for the BULKGENERATION step. Mirrors the {@code 3.operation=BULKGENERATION}
 * block of ODTOperations.properties.
 *
 * <p>RADXML sources can be provided as a folder ({@code srcPath}, usually the refresh
 * destination's RADXML folder) or as an explicit list file ({@code radxmlListFile}).
 * If {@code radxmlFolder} is given the app scans it for *.xml and writes radxmlList.txt
 * under {@code destPath}, which then takes precedence (per the tool's own rules).
 */
@Data
public class BulkGenerateForm {

    // Option A: explicit list file of RADXMLs
    private String radxmlListFile;

    // Option B: a folder to scan for *.xml -> radxmlList.txt
    private String radxmlFolder;

    // Option C: a local directory passed straight through as srcPath
    private String srcPath;

    /** EXTENSIBLE / NON_EXTENSIBLE / BOTH */
    private String fileType = "BOTH";

    /** Comma-separated artifacts to generate. */
    private String gen = DEFAULT_GEN;

    /** Destination path where all generated files (INC, JS, SPC, SQL, UIXML, ...) are written. */
    private String destPath;

    private CredentialOverride credentials = new CredentialOverride();

    public boolean usesRadxmlFolder() { return StringUtils.hasText(radxmlFolder); }
    public boolean usesRadxmlList()   { return StringUtils.hasText(radxmlListFile); }
    public boolean usesSrcPath()      { return StringUtils.hasText(srcPath); }

    /** Sensible default covering the artifacts listed in the retrofit doc / sample properties. */
    public static final String DEFAULT_GEN =
            "UIXML,SYS_JS,MAIN_SPC,MAIN_SQL,JAVA_FILES,UPLOAD_TABLE_DDL,XSD_FILES,MENU_DETAILS,"
          + "LABEL_DETAILS,AMEND_DETAILS,SUMMARY_DETAILS,SCREEN_DETAILS,LOV_DETAILS,BLOCK_PK_COLS,"
          + "XSD_DETAILS,CALL_FORM_DETAILS,BLOCK_DETAILS,DATASCR_DETAILS,FUNCTION_CALL_FORMS,"
          + "GATEWAY_DETAILS,NOTIFICATION_DETAILS,FUNCTION_PARAMETERS,PURGE_DETAILS,ARCHIVE_TBL_DEF";
}
