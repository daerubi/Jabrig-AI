package ai.jabrig.core.llm;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public final class NineRouterProvider implements LlmProvider {

    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final Duration timeout;
    private final HttpClient client;

    public NineRouterProvider(String baseUrl, String apiKey, String model, Duration timeout) {
        this.baseUrl = trimTrailingSlash(baseUrl == null ? "http://127.0.0.1:20130/v1" : baseUrl);
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? "my9model-free" : model.trim();
        this.timeout = timeout == null ? Duration.ofSeconds(4) : timeout;
        this.client = HttpClient.newBuilder().connectTimeout(this.timeout).build();
    }

    public static NineRouterProvider fromEnvironment() {
        String baseUrl = envOr("JABRIG_LLM_BASE_URL", "http://127.0.0.1:20130/v1");
        String apiKey = System.getenv("JABRIG_LLM_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            apiKey = readKeyFile();
        }
        String model = envOr("JABRIG_LLM_MODEL", "my9model-free");
        long timeoutMs = 4000L;
        String rawTimeout = System.getenv("JABRIG_LLM_TIMEOUT_MS");
        if (rawTimeout != null && !rawTimeout.isBlank()) {
            try {
                timeoutMs = Long.parseLong(rawTimeout.trim());
            } catch (NumberFormatException ignored) {
                timeoutMs = 4000L;
            }
        }
        return new NineRouterProvider(baseUrl, apiKey, model, Duration.ofMillis(timeoutMs));
    }

    public String name() {
        return "9router/" + model;
    }

    @Override
    public String complete(String systemPrompt, String userMessage) throws LlmException {
        String body = buildBody(systemPrompt, userMessage);
        LlmException lastFailure = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            try {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    return parseContent(response.body());
                }
                lastFailure = new LlmException("HTTP " + response.statusCode(), null);
                if (response.statusCode() < 500) {
                    break;
                }
            } catch (IOException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                lastFailure = new LlmException("gateway tidak dapat dijangkau", e);
            }
        }
        throw lastFailure == null ? new LlmException("gateway gagal", null) : lastFailure;
    }

    private String buildBody(String systemPrompt, String userMessage) {
        JsonObject root = new JsonObject();
        root.addProperty("model", model);
        root.addProperty("temperature", 0.9);
        JsonArray messages = new JsonArray();
        messages.add(message("system", systemPrompt == null ? "" : systemPrompt));
        messages.add(message("user", userMessage == null ? "" : userMessage));
        root.add("messages", messages);
        return root.toString();
    }

    private static JsonObject message(String role, String content) {
        JsonObject message = new JsonObject();
        message.addProperty("role", role);
        message.addProperty("content", content);
        return message;
    }

    private static String parseContent(String body) throws LlmException {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            return root.getAsJsonArray("choices")
                    .get(0).getAsJsonObject()
                    .getAsJsonObject("message")
                    .get("content").getAsString();
        } catch (RuntimeException e) {
            throw new LlmException("balasan gateway tidak valid", e);
        }
    }

    private static String readKeyFile() {
        try {
            Path path = Path.of(System.getProperty("user.home"), ".config/opencode/9router.key");
            if (!Files.isRegularFile(path)) {
                return "";
            }
            return Files.readAllLines(path).stream()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .findFirst().orElse("");
        } catch (IOException e) {
            return "";
        }
    }

    private static String envOr(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String trimTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
