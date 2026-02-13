package al.facilization.diffchecker.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class SourceDeltaResponse {
    private int index;
    private String basePath;
    private String sourcePath;
    private String directory;
    private ComparisonType comparisonType;
    private int changes;
    private List<SourceDeltaDetail> matches;
}
