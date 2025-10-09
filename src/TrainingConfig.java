public final class TrainingConfig {
    private final double learningRate;
    private final int maxEpochs;
    private final boolean adaptiveLearningRate;
    private final double decay;
    private final double momentum;

    public TrainingConfig(double learningRate, int maxEpochs, boolean adaptiveLearningRate, double decay, double momentum) {
        this.learningRate = learningRate;
        this.maxEpochs = maxEpochs;
        this.adaptiveLearningRate = adaptiveLearningRate;
        this.decay = decay;
        this.momentum = momentum;
    }

    public double learningRate() {
        return learningRate;
    }

    public int maxEpochs() {
        return maxEpochs;
    }

    public boolean adaptiveLearningRate() {
        return adaptiveLearningRate;
    }

    public double decay() {
        return decay;
    }

    public double momentum() {
        return momentum;
    }

    public static TrainingConfig defaults(double learningRate, int maxEpochs) {
        return new TrainingConfig(learningRate, maxEpochs, false, 0.0, 0.0);
    }
}
