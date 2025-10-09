import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

/**
 * General-purpose helper methods shared across the rebuild.
 */
public final class Util {
    private static final Map<String, String> ANSI_CODES = Map.ofEntries(
            Map.entry("black", "\u001B[30m"),
            Map.entry("red", "\u001B[31m"),
            Map.entry("green", "\u001B[32m"),
            Map.entry("yellow", "\u001B[33m"),
            Map.entry("blue", "\u001B[34m"),
            Map.entry("magenta", "\u001B[35m"),
            Map.entry("cyan", "\u001B[36m"),
            Map.entry("white", "\u001B[37m"),
            Map.entry("reset", "\u001B[0m")
    );

    private static final Scanner TERMINAL = new Scanner(System.in);
    private static boolean ansiEnabled = true;
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private Util() {
        // no instances
    }

    public static void setAnsiEnabled(boolean enabled) {
        ansiEnabled = enabled;
    }

    public static boolean isAnsiEnabled() {
        return ansiEnabled;
    }

    public static void section(String title) {
        String normalized = title == null ? "" : title.trim();
        if (normalized.isEmpty()) {
            normalized = "section";
        }
        String banner = "+ " + normalized + " ";
        int width = Math.max(0, 58 - banner.length());
        String line = "-".repeat(width);
        System.out.println(colourize(banner + line + "+", "cyan"));
    }

    public static String badge(String label) {
        String normalized = label == null ? "" : label.trim();
        if (normalized.isEmpty()) {
            return colourize("[n/a]", "yellow");
        }
        return colourize("[" + normalized + "]", "yellow");
    }


    public static boolean isNumeric(String candidate) {
        if (candidate == null) {
            return false;
        }
        try {
            Double.parseDouble(candidate);
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    public static double sum(double[] values) {
        double total = 0.0;
        for (double v : values) {
            total += v;
        }
        return total;
    }

    public static double mean(double[] values) {
        if (values.length == 0) {
            throw new IllegalArgumentException("Cannot compute mean of empty array");
        }
        return sum(values) / values.length;
    }

    public static double variance(double[] values) {
        if (values.length == 0) {
            throw new IllegalArgumentException("Cannot compute variance of empty array");
        }
        double mean = mean(values);
        double sumSquares = 0.0;
        for (double value : values) {
            double diff = value - mean;
            sumSquares += diff * diff;
        }
        return sumSquares / values.length;
    }

    public static double stdDev(double[] values) {
        return Math.sqrt(variance(values));
    }

    public static double min(double[] values) {
        if (values.length == 0) {
            throw new IllegalArgumentException("Cannot compute min of empty array");
        }
        double min = Double.POSITIVE_INFINITY;
        for (double value : values) {
            if (value < min) {
                min = value;
            }
        }
        return min;
    }

    public static double max(double[] values) {
        if (values.length == 0) {
            throw new IllegalArgumentException("Cannot compute max of empty array");
        }
        double max = Double.NEGATIVE_INFINITY;
        for (double value : values) {
            if (value > max) {
                max = value;
            }
        }
        return max;
    }

    public static double round(double value, int decimals) {
        if (decimals < 0) {
            return value;
        }
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }

    public static String colourize(String text, String colour) {
        if (!ansiEnabled || text == null) {
            return text == null ? "" : text;
        }
        String key = colour == null ? "" : colour.toLowerCase(Locale.ROOT);
        String start = ANSI_CODES.getOrDefault(key, "");
        String reset = ANSI_CODES.get("reset");
        return start + text + (start.isEmpty() ? "" : reset);
    }

    public static String timestamp() {
        return LocalDateTime.now().format(TIMESTAMP_FORMAT);
    }

    public static String sanitizeFileName(String input) {
        if (input == null || input.isBlank()) {
            return "untitled";
        }
        StringBuilder builder = new StringBuilder();
        for (char ch : input.toCharArray()) {
            if (Character.isLetterOrDigit(ch) || ch == '-' || ch == '_' || ch == '.') {
                builder.append(ch);
            } else {
                builder.append('_');
            }
        }
        return builder.toString();
    }

    public static String readLine(String prompt) {
        if (prompt != null && !prompt.isBlank()) {
            System.out.print(prompt);
        }
        String line = TERMINAL.nextLine();
        return line == null ? "" : line.trim();
    }

    public static void closeTerminal() {
        TERMINAL.close();
    }
}
