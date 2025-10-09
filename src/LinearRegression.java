/**
 * Simple two-dimensional linear regression diagnostics.
 */
public final class LinearRegression {
    private final double slope;
    private final double intercept;
    private final double meanX;
    private final double meanY;

    public LinearRegression(Dataset dataset) {
        if (dataset == null || !dataset.isLoaded()) {
            throw new IllegalArgumentException("Dataset must be loaded");
        }
        if (dataset.dimensions() < 2) {
            throw new IllegalArgumentException("Linear regression requires at least two features");
        }
        double[] xs = dataset.axis(0);
        double[] ys = dataset.axis(1);
        this.meanX = Util.mean(xs);
        this.meanY = Util.mean(ys);
        double numerator = 0;
        double denominator = 0;
        for (int i = 0; i < dataset.size(); i++) {
            double dx = xs[i] - meanX;
            double dy = ys[i] - meanY;
            numerator += dx * dy;
            denominator += dx * dx;
        }
        if (denominator == 0) {
            this.slope = 0;
        } else {
            this.slope = numerator / denominator;
        }
        this.intercept = meanY - (slope * meanX);
    }

    public void printReport() {
        Util.section("linear regression");
        System.out.printf(java.util.Locale.ROOT, " offset %-9.5f | slope %-9.5f%n", intercept, slope);
        System.out.printf(java.util.Locale.ROOT, " mean x %-9.5f | mean y %-9.5f%n", meanX, meanY);
        System.out.printf(java.util.Locale.ROOT, " segment length %-9.5f%n", segmentLength());
    }

    public double slope() {
        return slope;
    }

    public double intercept() {
        return intercept;
    }

    public double meanX() {
        return meanX;
    }

    public double meanY() {
        return meanY;
    }

    public double segmentLength() {
        double dx = -meanX;
        double dy = intercept - meanY;
        return Math.sqrt(dx * dx + dy * dy);
    }
}
