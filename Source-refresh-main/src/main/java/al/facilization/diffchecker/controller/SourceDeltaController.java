package al.facilization.diffchecker.controller;

import al.facilization.diffchecker.dto.*;
import al.facilization.diffchecker.service.SourceDeltaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/v1/source")
public class SourceDeltaController {

    private static final Logger log = LoggerFactory.getLogger(SourceDeltaController.class);
    @Autowired
    private SourceDeltaService sourceDeltaService;

    @PostMapping("/json")
    public List<SourceDeltaResponse> getMatchingSources(@RequestBody List<SourceDeltaRequest> dto) {
        return sourceDeltaService.getMatchingSourcesList(dto);
    }

    @GetMapping("/form")
    public String showForm(Model model) {
        SourceDeltaFormWrapper wrapper = new SourceDeltaFormWrapper();

        // ONLY add one empty request
        SourceDeltaRequest req = new SourceDeltaRequest();
        req.setComparisonType(ComparisonType.ALL);
        wrapper.getRequests().add(req);

        model.addAttribute("formWrapper", wrapper);
        model.addAttribute("comparisonTypes", ComparisonType.values());
        return "source-diff-form";
    }


    @PostMapping("/generate")
    public String generateReport(@ModelAttribute("formWrapper") SourceDeltaFormWrapper formWrapper,
                                 Model model, HttpSession session) {
        log.info("Generating report with {} requests", formWrapper.getRequests().size());
        List<SourceDeltaRequest> requests = formWrapper.getRequests();
        List<SourceDeltaResponse> blocks = sourceDeltaService.getMatchingSourcesList(requests);
        Map<Integer, List<SourceDeltaResponse>> groupedBlocks = blocks.stream()
                .collect(Collectors.groupingBy(SourceDeltaResponse::getIndex, LinkedHashMap::new, Collectors.toList()));

        if (blocks.isEmpty()) {
            log.warn("No matching sources found for the provided requests.");
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No matching sources found for the provided requests.");
        }

        // Keep the result available to the retrofit step so REFRESH can be driven
        // by the EQUAL RADXML files from this comparison.
        session.setAttribute(COMPARISON_RESULTS, blocks);

        model.addAttribute("groupedBlocks", groupedBlocks);
        return "source-diff-report";
    }

    /** Session key under which the latest comparison result is stored. */
    public static final String COMPARISON_RESULTS = "comparisonResults";


}
