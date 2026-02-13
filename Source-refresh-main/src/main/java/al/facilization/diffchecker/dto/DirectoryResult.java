package al.facilization.diffchecker.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DirectoryResult {
    private String directory;
    private List<SourceDeltaDetail> matches;
    private int changes;

    // constructor, getters, setters
}
