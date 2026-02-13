package al.facilization.diffchecker.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class SourceDeltaDetail {
    private String baseFile;
    private String sourceFile;
    private String status; // EQUAL or SIMILAR
}
