package al.facilization.diffchecker.retrofit.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** Outcome of a SilentODT invocation, surfaced on the result page. */
@Data
public class SilentOdtRunResult {

    private String operation;       // REFRESH or BULKGENERATION
    private boolean success;
    private int exitCode;
    private String command;         // sanitised command line that was run
    private String destPath;
    private String consoleOutput;   // stdout + stderr from the tool
    private String logTail;         // tail of the SilentODT log file, if found
    private List<String> generatedFiles = new ArrayList<>();
    private List<String> notes = new ArrayList<>();
    private String error;           // set when the run could not be started / failed hard
}
