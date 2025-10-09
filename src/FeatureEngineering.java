import java.util.Arrays;

public final class FeatureEngineering {
    private FeatureEngineering() {
    }

    public enum Expansion {
        NONE("Base features", (features) -> Arrays.copyOf(features, features.length)),
        QUADRATIC("Quadratic polynomial", FeatureEngineering::quadraticPolynomial),
        RADIAL_BASIS("Radial basis φ(x)=exp(-γ‖x‖²)", FeatureEngineering::radialBasis);

        private final String description;
        private final FeatureTransformer transformer;

        Expansion(String description, FeatureTransformer transformer) {
            this.description = description;
            this.transformer = transformer;
        }

        public String description() {
            return description;
        }

        public FeatureTransformer transformer() {
            return transformer;
        }
    }

    private static double[] quadraticPolynomial(double[] features) {
        double[] transformed = new double[features.length + features.length + 1];
        int index = 0;
        for (double value : features) {
            transformed[index++] = value;
        }
        for (double value : features) {
            transformed[index++] = value * value;
        }
        double cross = 0;
        for (int i = 0; i < features.length; i++) {
            for (int j = i + 1; j < features.length; j++) {
                cross += features[i] * features[j];
            }
        }
        transformed[index] = cross;
        return transformed;
    }

    private static double[] radialBasis(double[] features) {
        double norm = 0;
        for (double value : features) {
            norm += value * value;
        }
        double gamma = 0.05;
        double rbf = Math.exp(-gamma * norm);
        double[] transformed = Arrays.copyOf(features, features.length + 1);
        transformed[features.length] = rbf;
        return transformed;
    }
}
