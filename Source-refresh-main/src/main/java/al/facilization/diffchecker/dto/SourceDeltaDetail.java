package al.facilization.diffchecker.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class SourceDeltaDetail {
    private String baseFile;       // display name (relative, extension stripped)
    private String sourceFile;     // display name (relative, extension stripped)
    private String status;         // EQUAL or SIMILAR
    private String baseAbsolute;   // full path of the matched base file (with extension)
    private String sourceAbsolute; // full path of the matched source file (with extension)

    /** Backwards-compatible constructor (absolute paths unset). */
    public SourceDeltaDetail(String baseFile, String sourceFile, String status) {
        this(baseFile, sourceFile, status, null, null);
    }
}
