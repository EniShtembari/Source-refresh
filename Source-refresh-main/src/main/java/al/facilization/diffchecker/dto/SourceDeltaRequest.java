package al.facilization.diffchecker.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SourceDeltaRequest {
    private String basePath;
    private String sourcePath;
    private String[] directories;
    private ComparisonType comparisonType;
}
