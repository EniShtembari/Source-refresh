package al.facilization.diffchecker.util;

import al.facilization.diffchecker.dto.SourceDeltaDetail;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class SourceDeltaUtil {

    public static String removeFileExtensions(Path path) {
        String fileName = path.getFileName().toString();
        int firstDotIndex = fileName.indexOf('.');
        return firstDotIndex != -1 ? fileName.substring(0, firstDotIndex) : fileName;
    }

    public static boolean isEqual(String name1, String name2) {
        return name1.equals(name2);
    }

    public static boolean isSimilar(String name1, String name2) {
        return name1.contains(name2) || name2.contains(name1);
    }

    public static void logDirectoryError(Logger logger, String label, Path dir, Exception e) {
        logger.error("Error reading {} directory {}: {}", label, dir, e.getMessage());
    }

    public static void appendMatchRow(StringBuilder html, String status, String source, String base) {
        String cssClass = status.equals("EQUAL") ? "equal" : "similar";
        html.append("<tr class=\"").append(cssClass).append("\">")
                .append("<td>").append(status).append("</td>")
                .append("<td>").append(source).append("</td>")
                .append("<td>").append(base).append("</td>")
                .append("</tr>");
    }

    public static String generateReportFilename(String sourceName, String extension) {
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        return date + "-" + sourceName + "." + extension;
    }

    public static final String HTML_CSS = """
        <style>
            table { border-collapse: collapse; width: 100%; font-family: Arial, sans-serif; }
            th, td { border: 1px solid #ddd; padding: 8px; text-align: left; }
            th { background-color: #f2f2f2; }
            .equal { background-color: #d4edda; }
            .similar { background-color: #fff3cd; }
        </style>
        """;
}
