import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * REST API server for PolyLearn.
 * Provides endpoints for training models, making predictions, and managing model lifecycle.
 */
public final class ApiServer {
    
    private static final int DEFAULT_PORT = 8080;
    private static final Map<String, ModelSerializer.SerializedModel> MODEL_CACHE = new ConcurrentHashMap<>();

    private static final String VALID_API_KEY = System.getenv("POLYLEARN_API_KEY");
    private static final boolean AUTH_ENABLED = VALID_API_KEY != null && !VALID_API_KEY.isEmpty();
    
    private ApiServer() {
    }
    
    private static boolean validateApiKey(String providedKey) {
        if (!AUTH_ENABLED) {
            return true;  // Auth disabled if no API key configured
        }
        return VALID_API_KEY != null && VALID_API_KEY.equals(providedKey);
    }

    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;
        
        Javalin app = Javalin.create(config -> {
            config.showJavalinBanner = false;
            config.http.defaultContentType = "application/json";
        }).start(port);
        
        // Add authentication middleware
        app.before(ctx -> {
            if (AUTH_ENABLED && !ctx.path().equals("/health") && !ctx.path().equals("/api/docs")) {
                String apiKey = ctx.header("X-API-Key");
                if (!validateApiKey(apiKey)) {
                    ctx.status(401);
                    ctx.json(Map.of("error", "Unauthorized: Invalid or missing API key"));
                }
            }
        });

        System.out.println("╔═══════════════════════════════════════╗");
        System.out.println("║   PolyLearn REST API Server v1.0      ║");
        System.out.println("╠═══════════════════════════════════════╣");
        System.out.printf ("║   Listening on: http://localhost:%-5d║%n", port);
        System.out.println("╚═══════════════════════════════════════╝");
        System.out.println();

        // Health check endpoint
        app.get("/health", ctx -> {
            ctx.json(Map.of(
                    "status", "healthy",
                    "version", "1.0.0",
                    "modelsLoaded", MODEL_CACHE.size(),
                    "timestamp", System.currentTimeMillis()
            ));
        });

        // List available models
        app.get("/api/models", ctx -> {
            try {
                List<Path> models = ModelSerializer.listModels();
                List<Map<String, Object>> modelList = new ArrayList<>();
                
                for (Path path : models) {
                    String modelId = path.getFileName().toString().replace(".json", "");
                    modelList.add(Map.of(
                            "modelId", modelId,
                            "path", path.toString(),
                            "size", Files.size(path)
                    ));
                }
                
                ctx.json(Map.of("models", modelList, "count", modelList.size()));
            } catch (IOException e) {
                ctx.status(HttpStatus.INTERNAL_SERVER_ERROR);
                ctx.json(Map.of("error", e.getMessage()));
            }
        });

        // Get model details
        app.get("/api/models/{modelId}", ctx -> {
            String modelId = ctx.pathParam("modelId");
            
            try {
                ModelSerializer.SerializedModel model = loadModel(modelId);
                // Use HashMap for more than 10 entries
                var response = new java.util.HashMap<String, Object>();
                response.put("modelId", model.modelId());
                response.put("timestamp", model.timestamp());
                response.put("datasetLabel", model.datasetLabel());
                response.put("samples", model.samples());
                response.put("dimensions", model.dimensions());
                response.put("labels", model.labels());
                response.put("accuracy", model.accuracy());
                response.put("macroF1", model.macroF1());
                response.put("normalization", model.normalization().name());
                response.put("expansion", model.expansion().name());
                response.put("config", Map.of(
                        "learningRate", model.config().learningRate(),
                        "maxEpochs", model.config().maxEpochs(),
                        "momentum", model.config().momentum()
                ));
                ctx.json(response);
            } catch (IOException e) {
                ctx.status(HttpStatus.NOT_FOUND);
                ctx.json(Map.of("error", "Model not found: " + modelId));
            }
        });

        // Single prediction
        app.post("/api/predict/{modelId}", ctx -> {
            String modelId = ctx.pathParam("modelId");
            
            try {
                ModelSerializer.SerializedModel model = loadModel(modelId);
                
                // Parse request body
                Map<String, Object> body = ctx.bodyAsClass(Map.class);
                List<Double> featureList = (List<Double>) body.get("features");
                
                if (featureList == null || featureList.size() != model.dimensions()) {
                    ctx.status(HttpStatus.BAD_REQUEST);
                    ctx.json(Map.of("error", String.format(
                            "Expected %d features, got %d",
                            model.dimensions(),
                            featureList == null ? 0 : featureList.size()
                    )));
                    return;
                }

                double[] features = featureList.stream().mapToDouble(Double::doubleValue).toArray();
                String prediction = ModelSerializer.predict(model, features);

                ctx.json(Map.of(
                        "prediction", prediction,
                        "modelId", modelId,
                        "features", features
                ));
                
            } catch (IOException e) {
                ctx.status(HttpStatus.NOT_FOUND);
                ctx.json(Map.of("error", "Model not found: " + modelId));
            } catch (Exception e) {
                ctx.status(HttpStatus.BAD_REQUEST);
                ctx.json(Map.of("error", "Invalid request: " + e.getMessage()));
            }
        });

        // Batch prediction
        app.post("/api/predict-batch/{modelId}", ctx -> {
            String modelId = ctx.pathParam("modelId");
            
            try {
                ModelSerializer.SerializedModel model = loadModel(modelId);
                
                Map<String, Object> body = ctx.bodyAsClass(Map.class);
                List<List<Double>> featuresList = (List<List<Double>>) body.get("samples");
                
                if (featuresList == null || featuresList.isEmpty()) {
                    ctx.status(HttpStatus.BAD_REQUEST);
                    ctx.json(Map.of("error", "No samples provided"));
                    return;
                }

                List<String> predictions = new ArrayList<>();
                List<Map<String, Object>> errors = new ArrayList<>();
                
                for (int i = 0; i < featuresList.size(); i++) {
                    List<Double> featureList = featuresList.get(i);
                    
                    if (featureList.size() != model.dimensions()) {
                        errors.add(Map.of(
                                "index", i,
                                "error", String.format("Expected %d features, got %d",
                                        model.dimensions(), featureList.size())
                        ));
                        predictions.add("ERROR");
                        continue;
                    }

                    double[] features = featureList.stream().mapToDouble(Double::doubleValue).toArray();
                    predictions.add(ModelSerializer.predict(model, features));
                }

                Map<String, Object> response = new HashMap<>();
                response.put("predictions", predictions);
                response.put("count", predictions.size());
                response.put("modelId", modelId);
                if (!errors.isEmpty()) {
                    response.put("errors", errors);
                }
                
                ctx.json(response);
                
            } catch (IOException e) {
                ctx.status(HttpStatus.NOT_FOUND);
                ctx.json(Map.of("error", "Model not found: " + modelId));
            } catch (Exception e) {
                ctx.status(HttpStatus.BAD_REQUEST);
                ctx.json(Map.of("error", "Invalid request: " + e.getMessage()));
            }
        });

        // Train a new model from uploaded dataset
        app.post("/api/train", ctx -> {
            try {
                Map<String, Object> body = ctx.bodyAsClass(Map.class);
                
                // Parse training request
                String datasetLabel = (String) body.getOrDefault("datasetLabel", "api-training");
                List<Map<String, Object>> samples = (List<Map<String, Object>>) body.get("samples");
                String normalization = (String) body.getOrDefault("normalization", "NONE");
                String expansion = (String) body.getOrDefault("expansion", "NONE");
                Double learningRate = ((Number) body.getOrDefault("learningRate", 0.01)).doubleValue();
                Integer maxEpochs = ((Number) body.getOrDefault("maxEpochs", 1000)).intValue();
                String modelName = (String) body.get("modelName");
                
                // Input validation to prevent DOS attacks
                if (samples == null || samples.isEmpty()) {
                    ctx.status(HttpStatus.BAD_REQUEST);
                    ctx.json(Map.of("error", "No samples provided"));
                    return;
                }
                
                // Limit sample count to prevent memory exhaustion
                if (samples.size() > 100_000) {
                    ctx.status(HttpStatus.BAD_REQUEST);
                    ctx.json(Map.of("error", "Maximum 100,000 samples allowed"));
                    return;
                }
                
                // Validate learning rate
                if (learningRate <= 0 || learningRate > 1.0) {
                    ctx.status(HttpStatus.BAD_REQUEST);
                    ctx.json(Map.of("error", "Learning rate must be between 0 and 1"));
                    return;
                }
                
                // Validate max epochs
                if (maxEpochs < 1 || maxEpochs > 50_000) {
                    ctx.status(HttpStatus.BAD_REQUEST);
                    ctx.json(Map.of("error", "Max epochs must be between 1 and 50,000"));
                    return;
                }
                
                // Validate model name if provided
                if (modelName != null && !modelName.matches("^[a-zA-Z0-9_-]*$")) {
                    ctx.status(HttpStatus.BAD_REQUEST);
                    ctx.json(Map.of("error", "Model name can only contain alphanumeric characters, dash, and underscore"));
                    return;
                }

                // Convert to Dataset
                List<Dataset.Sample> datasetSamples = new ArrayList<>();
                for (Map<String, Object> sample : samples) {
                    String label = (String) sample.get("label");
                    List<Double> featureList = (List<Double>) sample.get("features");
                    double[] features = featureList.stream().mapToDouble(Double::doubleValue).toArray();
                    datasetSamples.add(new Dataset.Sample(label, features));
                }
                Dataset dataset = Dataset.fromSamples(datasetSamples);

                // Apply normalization
                DataNormalization.Strategy normStrategy = DataNormalization.Strategy.valueOf(normalization);
                DataNormalization.Result normResult = DataNormalization.apply(dataset, normStrategy);

                // Train perceptron
                TrainingConfig config = new TrainingConfig(learningRate, maxEpochs, false, 0.0, 0.0);
                FeatureEngineering.Expansion expStrategy = FeatureEngineering.Expansion.valueOf(expansion);
                Perceptron perceptron = new Perceptron(normResult.dataset(), config, expStrategy);

                // Save model
                ModelSerializer.SaveResult saveResult = ModelSerializer.saveModel(
                        perceptron,
                        datasetLabel,
                        dataset.size(),
                        dataset.dimensions(),
                        normResult,
                        modelName
                );

                // Clear cache to force reload
                MODEL_CACHE.remove(saveResult.modelId());

                ctx.status(HttpStatus.CREATED);
                ctx.json(Map.of(
                        "modelId", saveResult.modelId(),
                        "path", saveResult.path().toString(),
                        "accuracy", perceptron.accuracy(),
                        "macroF1", perceptron.macroF1(),
                        "samples", dataset.size()
                ));
                
            } catch (Exception e) {
                ctx.status(HttpStatus.BAD_REQUEST);
                ctx.json(Map.of("error", "Training failed: " + e.getMessage()));
                e.printStackTrace();
            }
        });

        // Delete a model
        app.delete("/api/models/{modelId}", ctx -> {
            String modelId = ctx.pathParam("modelId");
            
            // Whitelist validation - prevent path traversal
            if (!modelId.matches("^[a-zA-Z0-9_-]+$")) {
                ctx.status(HttpStatus.BAD_REQUEST);
                ctx.json(Map.of("error", "Invalid model ID format"));
                return;
            }
            
            try {
                Path modelPath = Paths.get("artifacts", "models", modelId + ".json").toRealPath();
                Path modelsDir = Paths.get("artifacts", "models").toRealPath();
                
                // Canonical path check to prevent directory traversal
                if (!modelPath.getParent().equals(modelsDir)) {
                    ctx.status(HttpStatus.BAD_REQUEST);
                    ctx.json(Map.of("error", "Invalid model path"));
                    return;
                }
                
                if (Files.exists(modelPath)) {
                    Files.delete(modelPath);
                    MODEL_CACHE.remove(modelId);
                    ctx.json(Map.of("message", "Model deleted", "modelId", modelId));
                } else {
                    ctx.status(HttpStatus.NOT_FOUND);
                    ctx.json(Map.of("error", "Model not found"));
                }
            } catch (java.nio.file.NoSuchFileException e) {
                ctx.status(HttpStatus.NOT_FOUND);
                ctx.json(Map.of("error", "Model not found"));
            } catch (IOException e) {
                ctx.status(HttpStatus.INTERNAL_SERVER_ERROR);
                ctx.json(Map.of("error", "Failed to delete model"));
            }
        });

        // API documentation
        app.get("/api/docs", ctx -> {
            ctx.html(generateApiDocs());
        });

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down API server...");
            app.stop();
        }));
    }

    private static ModelSerializer.SerializedModel loadModel(String modelId) throws IOException {
        return MODEL_CACHE.computeIfAbsent(modelId, id -> {
            try {
                return ModelSerializer.loadModel(id);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
    }

    private static String generateApiDocs() {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <title>PolyLearn API Documentation</title>
                    <style>
                        body { font-family: monospace; margin: 40px; background: #1e1e1e; color: #d4d4d4; }
                        h1 { color: #4ec9b0; }
                        h2 { color: #569cd6; margin-top: 30px; }
                        .endpoint { background: #252526; padding: 15px; margin: 10px 0; border-left: 3px solid #4ec9b0; }
                        .method { color: #ce9178; font-weight: bold; }
                        code { background: #333; padding: 2px 6px; }
                        pre { background: #2d2d2d; padding: 15px; overflow-x: auto; }
                    </style>
                </head>
                <body>
                    <h1>🚀 PolyLearn REST API</h1>
                    <p>Production-ready ML classification API</p>
                    
                    <h2>Endpoints</h2>
                    
                    <div class="endpoint">
                        <span class="method">GET</span> <code>/health</code>
                        <p>Health check and service status</p>
                    </div>
                    
                    <div class="endpoint">
                        <span class="method">GET</span> <code>/api/models</code>
                        <p>List all available trained models</p>
                    </div>
                    
                    <div class="endpoint">
                        <span class="method">GET</span> <code>/api/models/{modelId}</code>
                        <p>Get model metadata and performance metrics</p>
                    </div>
                    
                    <div class="endpoint">
                        <span class="method">POST</span> <code>/api/predict/{modelId}</code>
                        <p>Predict single sample</p>
                        <pre>{"features": [1.5, 2.3]}</pre>
                    </div>
                    
                    <div class="endpoint">
                        <span class="method">POST</span> <code>/api/predict-batch/{modelId}</code>
                        <p>Predict multiple samples</p>
                        <pre>{"samples": [[1.5, 2.3], [3.2, 1.1]]}</pre>
                    </div>
                    
                    <div class="endpoint">
                        <span class="method">POST</span> <code>/api/train</code>
                        <p>Train a new model</p>
                        <pre>{
  "datasetLabel": "my-model",
  "samples": [
    {"label": "A", "features": [1.0, 2.0]},
    {"label": "B", "features": [3.0, 4.0]}
  ],
  "normalization": "Z_SCORE",
  "expansion": "NONE",
  "learningRate": 0.01,
  "maxEpochs": 1000,
  "modelName": "my-custom-model"
}</pre>
                    </div>
                    
                    <div class="endpoint">
                        <span class="method">DELETE</span> <code>/api/models/{modelId}</code>
                        <p>Delete a trained model</p>
                    </div>
                    
                    <h2>Example Usage</h2>
                    <pre># Train a model
curl -X POST http://localhost:8080/api/train \\
  -H "Content-Type: application/json" \\
  -d '{"samples": [{"label": "A", "features": [1.0, 2.0]}, ...], "modelName": "test-model"}'

# Make prediction
curl -X POST http://localhost:8080/api/predict/test-model \\
  -H "Content-Type: application/json" \\
  -d '{"features": [1.5, 2.5]}'</pre>
                </body>
                </html>
                """;
    }
}
