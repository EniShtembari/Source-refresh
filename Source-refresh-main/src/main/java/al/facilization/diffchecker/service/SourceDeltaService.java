package al.facilization.diffchecker.service;

import al.facilization.diffchecker.util.SourceDeltaEngine;
import al.facilization.diffchecker.dto.SourceDeltaDetail;
import al.facilization.diffchecker.dto.SourceDeltaRequest;
import al.facilization.diffchecker.dto.SourceDeltaResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@Service
public class SourceDeltaService {
    private final Logger logger = LoggerFactory.getLogger(SourceDeltaService.class);

    public List<SourceDeltaResponse> getMatchingSourcesList(List<SourceDeltaRequest> requests) {
        List<SourceDeltaResponse> results = new ArrayList<>();

        for (int i = 0; i < requests.size(); i++) {
            logger.info("Processing request {} of {}", i + 1, requests.size());
            SourceDeltaRequest dto = requests.get(i);
            for (String directory : dto.getDirectories()) {
                logger.info("Comparing directory: {}", directory);
                String normalizedSourcePath = (dto.getSourcePath() + "/" + directory).replace('\\', '/');
                String normalizedBasePath = (dto.getBasePath() + "/" + directory).replace('\\', '/');

                Path sourceDir = Paths.get(normalizedSourcePath);
                Path baseDir = Paths.get(normalizedBasePath);
                List<SourceDeltaDetail> matches = new ArrayList<>();
                logger.info("Comparing source directory: {} with base directory: {}", sourceDir, baseDir);
                int changes = SourceDeltaEngine.compareDirectories(sourceDir, baseDir, matches, dto.getComparisonType());

                String basePathNormalized = (dto.getBasePath() + directory).replace('\\', '/');
                String sourcePathNormalized = (dto.getSourcePath() + directory).replace('\\', '/');

                results.add(new SourceDeltaResponse(
                        i+1,
                        basePathNormalized,
                        sourcePathNormalized,
                        directory,
                        dto.getComparisonType(),
                        changes,
                        matches
                ));

                logger.info("Directory: {} - Changes: {}", directory, changes);
            }
        }

        return results;
    }
}
