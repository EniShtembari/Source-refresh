package al.facilization.diffchecker.util;

import al.facilization.diffchecker.dto.ComparisonType;
import al.facilization.diffchecker.dto.SourceDeltaDetail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.stream.Stream;

public class SourceDeltaEngine {
    private static final Logger logger = LoggerFactory.getLogger(SourceDeltaEngine.class);

    /**
     * Recursively compare every file in sourceDir against every file in baseDir,
     * matching only on the filename up to the first dot.
     */
    public static int compareDirectories(Path sourceDir, Path baseDir,
                                         List<SourceDeltaDetail> matches,
                                         ComparisonType comparisonType) {
        int changes = 0;

        try (Stream<Path> sourceFiles = Files.walk(sourceDir).filter(Files::isRegularFile)) {
            for (Path sourceFile : (Iterable<Path>) sourceFiles::iterator) {
                String sourceRelative = stripBeforeDot(sourceDir.relativize(sourceFile).toString().replace('\\', '/'));
                String sourceNameKey = stripBeforeDot(sourceFile.getFileName().toString());

                try (Stream<Path> baseFiles = Files.walk(baseDir).filter(Files::isRegularFile)) {
                    changes += processBaseFiles(baseFiles, baseDir, sourceNameKey, sourceRelative,
                            sourceFile, comparisonType, matches, logger);
                } catch (IOException e) {
                    SourceDeltaUtil.logDirectoryError(logger, "base", baseDir, e);
                }
            }
        } catch (IOException e) {
            SourceDeltaUtil.logDirectoryError(logger, "source", sourceDir, e);
        }

        return changes;
    }

    /** Strip everything after (and including) the first dot in the filename. */
    private static String stripBeforeDot(String path) {
        int idx = path.indexOf('.');
        return (idx == -1) ? path : path.substring(0, idx);
    }

    private static int processBaseFiles(Stream<Path> baseFiles, Path baseDir,
                                        String sourceNameKey, String sourceRelative,
                                        Path sourceFile, ComparisonType comparisonType,
                                        List<SourceDeltaDetail> matches, Logger logger) {
        int changes = 0;
        String sourceAbsolute = sourceFile.toAbsolutePath().toString();

        for (Path baseFile : (Iterable<Path>) baseFiles::iterator) {
            String baseRelative = stripBeforeDot(baseDir.relativize(baseFile).toString().replace('\\', '/'));
            String baseNameKey = stripBeforeDot(baseFile.getFileName().toString());
            String baseAbsolute = baseFile.toAbsolutePath().toString();

            logger.debug("Comparing [{}] vs [{}]", sourceNameKey, baseNameKey);

            boolean isEqual = sourceNameKey.equals(baseNameKey);
            boolean isSimilar = !isEqual && SourceDeltaUtil.isSimilar(sourceNameKey, baseNameKey);

            switch (comparisonType) {
                case EQUAL:
                    if (isEqual) {
                        matches.add(new SourceDeltaDetail(baseRelative, sourceRelative, "EQUAL", baseAbsolute, sourceAbsolute));
                        changes++;
                    }
                    break;
                case SIMILAR:
                    if (isSimilar) {
                        matches.add(new SourceDeltaDetail(baseRelative, sourceRelative, "SIMILAR", baseAbsolute, sourceAbsolute));
                        changes++;
                    }
                    break;
                case ALL:
                    if (isEqual) {
                        matches.add(new SourceDeltaDetail(baseRelative, sourceRelative, "EQUAL", baseAbsolute, sourceAbsolute));
                        changes++;
                    } else if (isSimilar) {
                        matches.add(new SourceDeltaDetail(baseRelative, sourceRelative, "SIMILAR", baseAbsolute, sourceAbsolute));
                        changes++;
                    }
                    break;
            }
        }

        return changes;
    }


}
