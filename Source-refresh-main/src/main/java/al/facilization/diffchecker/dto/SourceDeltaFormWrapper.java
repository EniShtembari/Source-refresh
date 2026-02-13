package al.facilization.diffchecker.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class SourceDeltaFormWrapper {
    private List<SourceDeltaRequest> requests = new ArrayList<>();
}
