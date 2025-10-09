import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class PlotExporter {
    private static final Path PLOT_DIR = Paths.get("artifacts", "plots");
    private static final String[] PALETTE = {
            "#e63946", "#457b9d", "#2a9d8f", "#f4a261", "#e9c46a",
            "#8d99ae", "#06d6a0", "#118ab2", "#073b4c", "#8338ec",
            "#ff006e", "#fb5607", "#bc6c25", "#1d3557", "#ef476f"
    };

    private PlotExporter() {
    }

    public static Path export(Dataset dataset,
                              LinearRegression regression,
                              Perceptron perceptron,
                              FeatureEngineering.Expansion expansion,
                              String datasetLabel,
                              DataNormalization.Strategy normalization,
                              String runId) throws IOException {
        if (dataset.dimensions() < 2) {
            throw new IllegalArgumentException("Plot export requires at least two dimensions");
        }
        Files.createDirectories(PLOT_DIR);
        String name = String.format(Locale.ROOT, "%s_%s.svg", Util.sanitizeFileName(datasetLabel), runId);
        Path target = PLOT_DIR.resolve(name);
        String svg = buildSvg(dataset, regression, perceptron, expansion, datasetLabel, normalization, runId);
        Files.writeString(target, svg, StandardCharsets.UTF_8);
        return target;
    }

    private static String buildSvg(Dataset dataset,
                                   LinearRegression regression,
                                   Perceptron perceptron,
                                   FeatureEngineering.Expansion expansion,
                                   String datasetLabel,
                                   DataNormalization.Strategy normalization,
                                   String runId) {
        double minX = dataset.min(0);
        double maxX = dataset.max(0);
        double minY = dataset.min(1);
        double maxY = dataset.max(1);
        if (minX == maxX) {
            minX -= 1;
            maxX += 1;
        }
        if (minY == maxY) {
            minY -= 1;
            maxY += 1;
        }
        double padding = 0.1;
        double spanX = maxX - minX;
        double spanY = maxY - minY;
        minX -= spanX * padding;
        maxX += spanX * padding;
        minY -= spanY * padding;
        maxY += spanY * padding;

        double width = 960;
        double height = 720;
        double margin = 60;
        double scaleX = (width - margin * 2) / (maxX - minX);
        double scaleY = (height - margin * 2) / (maxY - minY);

        Map<String, Integer> labelIndex = new HashMap<>();
        List<String> labels = perceptron.labels();
        for (int i = 0; i < labels.size(); i++) {
            labelIndex.put(labels.get(i), i);
        }

        double[] axisMeans = new double[dataset.dimensions()];
        for (int axis = 0; axis < dataset.dimensions(); axis++) {
            axisMeans[axis] = Util.mean(dataset.axis(axis));
        }

        StringBuilder svg = new StringBuilder();
        svg.append(String.format(Locale.ROOT,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%.0f\" height=\"%.0f\" viewBox=\"0 0 %.0f %.0f\">%n",
                width, height, width, height));
        svg.append(String.format(Locale.ROOT,
                "<rect width=\"%.0f\" height=\"%.0f\" fill=\"#0b132b\"/>%n", width, height));

        renderDecisionBackground(svg, dataset, perceptron, expansion, minX, minY, scaleX, scaleY, width, height, margin, axisMeans);
        renderAxes(svg, width, height, margin);
        renderRegression(svg, regression, minX, maxX, minY, maxY, scaleX, scaleY, height, margin);
        renderSamples(svg, dataset, labelIndex, minX, minY, scaleX, scaleY, height, margin, labels);
        renderLegend(svg, labels, width, margin);

        svg.append(String.format(Locale.ROOT,
                "<text x=\"%f\" y=\"%f\" fill=\"#ffffff\" font-size=\"18\" font-family=\"Verdana\">Dataset: %s | Normalization: %s | Run: %s</text>%n",
                margin, margin - 20, escape(datasetLabel), normalization.name(), runId));
        svg.append("</svg>");
        return svg.toString();
    }

    private static void renderDecisionBackground(StringBuilder svg,
                                                 Dataset dataset,
                                                 Perceptron perceptron,
                                                 FeatureEngineering.Expansion expansion,
                                                 double minX,
                                                 double minY,
                                                 double scaleX,
                                                 double scaleY,
                                                 double width,
                                                 double height,
                                                 double margin,
                                                 double[] axisMeans) {
        double[][] weights = perceptron.weights();
        FeatureTransformer transformer = expansion.transformer();
        int classes = perceptron.labels().size();
        if (classes == 0) {
            return;
        }
        int resolution = 80;
        double stepX = (width - margin * 2) / resolution;
        double stepY = (height - margin * 2) / resolution;
        double domainRangeX = (width - margin * 2) / scaleX;
        double domainRangeY = (height - margin * 2) / scaleY;
        double domainStepX = domainRangeX / resolution;
        double domainStepY = domainRangeY / resolution;
        if (domainStepX == 0) {
            domainStepX = 1.0 / resolution;
        }
        if (domainStepY == 0) {
            domainStepY = 1.0 / resolution;
        }

        for (int gx = 0; gx < resolution; gx++) {
            for (int gy = 0; gy < resolution; gy++) {
                double domainX = minX + gx * domainStepX;
                double domainY = minY + gy * domainStepY;
                double[] base = Arrays.copyOf(axisMeans, axisMeans.length);
                base[0] = domainX;
                base[1] = domainY;
                double[] transformed = transformer.transform(base);
                double[] extended = Arrays.copyOf(transformed, transformed.length + 1);
                extended[transformed.length] = 1.0;

                int best = 0;
                double bestScore = Double.NEGATIVE_INFINITY;
                for (int c = 0; c < classes; c++) {
                    double score = 0.0;
                    for (int axis = 0; axis < extended.length; axis++) {
                        score += extended[axis] * weights[c][axis];
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = c;
                    }
                }

                double px = margin + (domainX - minX) * scaleX;
                double py = height - margin - (domainY - minY) * scaleY;
                String color = palette(best, 0.25);
                svg.append(String.format(Locale.ROOT,
                        "<rect x=\"%.2f\" y=\"%.2f\" width=\"%.2f\" height=\"%.2f\" fill=\"%s\" stroke=\"none\"/>%n",
                        px, py, stepX + 1, stepY + 1, color));
            }
        }
    }

    private static void renderAxes(StringBuilder svg, double width, double height, double margin) {
        svg.append(String.format(Locale.ROOT,
                "<line x1=\"%f\" y1=\"%f\" x2=\"%f\" y2=\"%f\" stroke=\"#ffffff\" stroke-width=\"2\" opacity=\"0.8\"/>%n",
                margin, height - margin, width - margin, height - margin));
        svg.append(String.format(Locale.ROOT,
                "<line x1=\"%f\" y1=\"%f\" x2=\"%f\" y2=\"%f\" stroke=\"#ffffff\" stroke-width=\"2\" opacity=\"0.8\"/>%n",
                margin, margin, margin, height - margin));
    }

    private static void renderRegression(StringBuilder svg,
                                         LinearRegression regression,
                                         double minX,
                                         double maxX,
                                         double minY,
                                         double maxY,
                                         double scaleX,
                                         double scaleY,
                                         double height,
                                         double margin) {
        double x1 = minX;
        double x2 = maxX;
        double y1 = regression.slope() * x1 + regression.intercept();
        double y2 = regression.slope() * x2 + regression.intercept();
        y1 = clamp(y1, minY, maxY);
        y2 = clamp(y2, minY, maxY);
        double px1 = margin + (x1 - minX) * scaleX;
        double py1 = height - margin - (y1 - minY) * scaleY;
        double px2 = margin + (x2 - minX) * scaleX;
        double py2 = height - margin - (y2 - minY) * scaleY;
        svg.append(String.format(Locale.ROOT,
                "<line x1=\"%.2f\" y1=\"%.2f\" x2=\"%.2f\" y2=\"%.2f\" stroke=\"#ffd166\" stroke-width=\"3\" stroke-dasharray=\"6 4\"/>%n",
                px1, py1, px2, py2));
    }

    private static void renderSamples(StringBuilder svg,
                                      Dataset dataset,
                                      Map<String, Integer> labelIndex,
                                      double minX,
                                      double minY,
                                      double scaleX,
                                      double scaleY,
                                      double height,
                                      double margin,
                                      List<String> labels) {
        for (Dataset.Sample sample : dataset.samples()) {
            double x = sample.features()[0];
            double y = sample.features()[1];
            double px = margin + (x - minX) * scaleX;
            double py = height - margin - (y - minY) * scaleY;
            String labelKey = sample.label().toUpperCase(Locale.ROOT);
            int index = labelIndex.getOrDefault(labelKey, 0);
            String fill = palette(index, 0.95);
            svg.append(String.format(Locale.ROOT,
                    "<circle cx=\"%.2f\" cy=\"%.2f\" r=\"5\" fill=\"%s\" stroke=\"#0b132b\" stroke-width=\"1\"/>%n",
                    px, py, fill));
        }
    }

    private static void renderLegend(StringBuilder svg, List<String> labels, double width, double margin) {
        double x = width - margin - 200;
        double y = margin;
    double legendHeight = labels.size() * 26 + 60;
    svg.append(String.format(Locale.ROOT,
        "<rect x=\"%f\" y=\"%f\" width=\"180\" height=\"%f\" rx=\"12\" ry=\"12\" fill=\"#1c2541\" opacity=\"0.9\"/>%n",
        x, y, legendHeight));
        svg.append(String.format(Locale.ROOT,
                "<text x=\"%f\" y=\"%f\" fill=\"#ffffff\" font-size=\"16\" font-family=\"Verdana\">Legend</text>%n",
                x + 16, y + 24));
        double offsetY = y + 46;
        svg.append(String.format(Locale.ROOT,
                "<rect x=\"%f\" y=\"%f\" width=\"18\" height=\"18\" fill=\"#ffd166\" stroke=\"#ffffff\" stroke-width=\"1\"/>%n",
                x + 16, offsetY));
        svg.append(String.format(Locale.ROOT,
                "<text x=\"%f\" y=\"%f\" fill=\"#ffffff\" font-size=\"14\" font-family=\"Verdana\">Linear regression</text>%n",
                x + 40, offsetY + 14));
        offsetY += 28;
        for (int i = 0; i < labels.size(); i++) {
            String label = labels.get(i);
            String color = palette(i, 0.95);
            svg.append(String.format(Locale.ROOT,
                    "<rect x=\"%f\" y=\"%f\" width=\"18\" height=\"18\" fill=\"%s\" stroke=\"#ffffff\" stroke-width=\"1\"/>%n",
                    x + 16, offsetY, color));
            svg.append(String.format(Locale.ROOT,
                    "<text x=\"%f\" y=\"%f\" fill=\"#ffffff\" font-size=\"14\" font-family=\"Verdana\">%s</text>%n",
                    x + 40, offsetY + 14, escape(label)));
            offsetY += 24;
        }
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private static String palette(int index, double opacity) {
        String colour = PALETTE[index % PALETTE.length];
        if (opacity >= 1.0) {
            return colour;
        }
        int r = Integer.parseInt(colour.substring(1, 3), 16);
        int g = Integer.parseInt(colour.substring(3, 5), 16);
        int b = Integer.parseInt(colour.substring(5, 7), 16);
        return String.format(Locale.ROOT, "rgba(%d,%d,%d,%.2f)", r, g, b, opacity);
    }

    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
