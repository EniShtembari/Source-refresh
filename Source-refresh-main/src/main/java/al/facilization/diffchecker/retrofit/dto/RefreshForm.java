package al.facilization.diffchecker.retrofit.dto;

import lombok.Data;
import org.springframework.util.StringUtils;

/**
 * Inputs for the REFRESH (RADXML upgrade) step. Mirrors the {@code 3.operation=REFRESH}
 * block of ODTOperations.properties.
 *
 * <p>The source/base RADXML lists can be provided two ways:
 * <ul>
 *   <li>as ready-made list files ({@code srcFileList} / {@code baseFileList}), or</li>
 *   <li>as folders ({@code srcFolder} / {@code baseFolder}) which the app scans for
 *       *.xml and writes into list files under {@code destPath} (like GenerateFileList.bat).</li>
 * </ul>
 */
@Data
public class RefreshForm {

    /**
     * When true, the source/base lists are built from the EQUAL RADXML files of the
     * last comparison (held in the session) instead of from folders/list files.
     */
    private boolean fromComparison = true;

    /** SOURCE_REFRESH / CHILD_REFRESH / SCRCHILD_REFRESH */
    private String refreshType = "SOURCE_REFRESH";

    // Option A: explicit list files
    private String srcFileList;
    private String baseFileList;

    // Option B: folders to scan for *.xml
    private String srcFolder;
    private String baseFolder;

    /** KERNEL / CLUSTER / CUSTOM */
    private String srcRelType = "CUSTOM";
    private String baseRelType = "KERNEL";

    /** Destination path where the refreshed RAD_CUSTOM files are written. */
    private String destPath;

    private CredentialOverride credentials = new CredentialOverride();

    public boolean usesSrcFolder()  { return StringUtils.hasText(srcFolder); }
    public boolean usesBaseFolder() { return StringUtils.hasText(baseFolder); }
}
