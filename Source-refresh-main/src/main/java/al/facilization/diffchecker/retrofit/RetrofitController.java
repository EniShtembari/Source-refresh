package al.facilization.diffchecker.retrofit;

import al.facilization.diffchecker.controller.SourceDeltaController;
import al.facilization.diffchecker.dto.SourceDeltaResponse;
import al.facilization.diffchecker.retrofit.config.SilentOdtConfig;
import al.facilization.diffchecker.retrofit.dto.BulkGenerateForm;
import al.facilization.diffchecker.retrofit.dto.RefreshForm;
import al.facilization.diffchecker.retrofit.dto.SilentOdtRunResult;
import al.facilization.diffchecker.retrofit.service.RetrofitService;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Drives the retrofit steps that follow the source comparison:
 * REFRESH (RADXML upgrade) and BULKGENERATION (artifact generation).
 */
@Controller
@RequestMapping("/v1/retrofit")
public class RetrofitController {

    private static final Logger log = LoggerFactory.getLogger(RetrofitController.class);

    private final RetrofitService retrofitService;
    private final SilentOdtConfig config;

    public RetrofitController(RetrofitService retrofitService, SilentOdtConfig config) {
        this.retrofitService = retrofitService;
        this.config = config;
    }

    @GetMapping("/form")
    public String form(Model model, HttpSession session) {
        if (!model.containsAttribute("refreshForm")) {
            model.addAttribute("refreshForm", new RefreshForm());
        }
        if (!model.containsAttribute("bulkForm")) {
            model.addAttribute("bulkForm", new BulkGenerateForm());
        }
        model.addAttribute("silentOdtHome", config.getHome());
        model.addAttribute("equalRadxmlCount", countEqualRadxml(session));
        return "retrofit-form";
    }

    @PostMapping("/refresh")
    public String refresh(@ModelAttribute("refreshForm") RefreshForm form, Model model, HttpSession session) {
        log.info("REFRESH requested (fromComparison={}, refreshType={}, dest={})",
                form.isFromComparison(), form.getRefreshType(), form.getDestPath());
        SilentOdtRunResult result;
        if (form.isFromComparison()) {
            List<SourceDeltaResponse> comparison = comparisonFromSession(session);
            if (comparison == null) {
                result = new SilentOdtRunResult();
                result.setOperation("REFRESH");
                result.setSuccess(false);
                result.setError("No comparison result in this session. Run a comparison first, "
                        + "or untick 'Use EQUAL RADXML files from last comparison' and provide folders/lists.");
            } else {
                result = retrofitService.runRefreshFromComparison(form, comparison);
            }
        } else {
            result = retrofitService.runRefresh(form);
        }
        model.addAttribute("result", result);
        return "retrofit-result";
    }

    @SuppressWarnings("unchecked")
    private List<SourceDeltaResponse> comparisonFromSession(HttpSession session) {
        Object attr = session.getAttribute(SourceDeltaController.COMPARISON_RESULTS);
        return (attr instanceof List) ? (List<SourceDeltaResponse>) attr : null;
    }

    private long countEqualRadxml(HttpSession session) {
        List<SourceDeltaResponse> comparison = comparisonFromSession(session);
        if (comparison == null) return 0;
        return comparison.stream()
                .filter(b -> b.getMatches() != null)
                .flatMap(b -> b.getMatches().stream())
                .filter(m -> "EQUAL".equals(m.getStatus()))
                .map(m -> m.getSourceAbsolute())
                .filter(s -> s != null && s.toLowerCase().endsWith(".xml"))
                .distinct()
                .count();
    }

    @PostMapping("/bulkgenerate")
    public String bulkGenerate(@ModelAttribute("bulkForm") BulkGenerateForm form, Model model) {
        log.info("BULKGENERATION requested (dest={})", form.getDestPath());
        SilentOdtRunResult result = retrofitService.runBulkGenerate(form);
        model.addAttribute("result", result);
        return "retrofit-result";
    }
}
