package ai.jabrig.core.llm;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public final class NineRouterProvider implements LlmProvider {

    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final Duration timeout;

    public NineRouterProvider(String baseUrl, String apiKey, String model, Duration timeout) {
        this.baseUrl = trimTrailingSlash(baseUrl == null ? "http://127.0.0.1:20130/v1" : baseUrl);
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? "my9model-free" : model.trim();
        this.timeout = timeout == null ? Duration.ofSeconds(4) : timeout;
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
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(baseUrl + "/chat/completions").openConnection();
                int timeoutMs = (int) Math.max(1, Math.min(Integer.MAX_VALUE, timeout.toMillis()));
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(timeoutMs);
                connection.setReadTimeout(timeoutMs);
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setRequestProperty("Authorization", "Bearer " + apiKey);
                connection.setDoOutput(true);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
                int status = connection.getResponseCode();
                if (status >= 200 && status < 300) {
                    return parseContent(readBody(connection.getInputStream()));
                }
                lastFailure = new LlmException("HTTP " + status, null);
                if (status < 500) {
                    break;
                }
            } catch (IOException e) {
                lastFailure = new LlmException("gateway tidak dapat dijangkau", e);
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
        throw lastFailure == null ? new LlmException("gateway gagal", null) : lastFailure;
    }

    private static String readBody(InputStream in) throws IOException {
        try (InputStream stream = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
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
