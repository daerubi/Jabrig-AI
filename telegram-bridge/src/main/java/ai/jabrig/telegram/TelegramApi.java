package ai.jabrig.telegram;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class TelegramApi {

    private final String baseUrl;
    private final String token;

    public TelegramApi(String baseUrl, String token) {
        String root = baseUrl == null || baseUrl.isBlank()
                ? "https://api.telegram.org/bot" + (token == null ? "" : token)
                : baseUrl;
        this.baseUrl = root.endsWith("/") ? root.substring(0, root.length() - 1) : root;
        this.token = token == null ? "" : token;
    }

    public List<Update> getUpdates(long offset) {
        try {
            String url = baseUrl + "/getUpdates?offset=" + offset + "&timeout=5";
            JsonObject root = JsonParser.parseString(get(url)).getAsJsonObject();
            JsonArray result = root.getAsJsonArray("result");
            List<Update> updates = new ArrayList<>();
            if (result == null) {
                return updates;
            }
            for (JsonElement element : result) {
                JsonObject item = element.getAsJsonObject();
                long updateId = item.get("update_id").getAsLong();
                JsonObject message = item.getAsJsonObject("message");
                if (message == null) {
                    continue;
                }
                long chatId = message.getAsJsonObject("chat").get("id").getAsLong();
                String text = message.has("text") && !message.get("text").isJsonNull()
                        ? message.get("text").getAsString() : "";
                String photoPath = "";
                if (message.has("photo") && message.get("photo").isJsonArray()
                        && message.getAsJsonArray("photo").size() > 0) {
                    photoPath = message.getAsJsonArray("photo").toString();
                }
                if (text.isBlank() && message.has("caption") && !message.get("caption").isJsonNull()) {
                    text = message.get("caption").getAsString();
                }
                updates.add(new Update(updateId, chatId, text, photoPath));
            }
            return updates;
        } catch (RuntimeException | IOException e) {
            return List.of();
        }
    }

    public void sendMessage(long chatId, String text) {
        JsonObject body = new JsonObject();
        body.addProperty("chat_id", chatId);
        body.addProperty("text", text == null ? "" : text);
        try {
            post(baseUrl + "/sendMessage", body.toString());
        } catch (IOException e) {
            throw new IllegalStateException("Gagal mengirim balasan Telegram: " + e.getMessage(), e);
        }
    }

    public void sendPhoto(long chatId, String path, String caption) {
        JsonObject body = new JsonObject();
        body.addProperty("chat_id", chatId);
        body.addProperty("photo", path);
        body.addProperty("caption", caption == null ? "" : caption);
        try {
            post(baseUrl + "/sendPhoto", body.toString());
        } catch (IOException e) {
            throw new IllegalStateException("Gagal mengirim foto Telegram: " + e.getMessage(), e);
        }
    }

    public String token() {
        return token;
    }

    private static String get(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(6000);
            connection.setReadTimeout(10000);
            return read(check(connection));
        } finally {
            connection.disconnect();
        }
    }

    private static void post(String url, String body) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(6000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
            check(connection);
        } finally {
            connection.disconnect();
        }
    }

    private static InputStream check(HttpURLConnection connection) throws IOException {
        int status = connection.getResponseCode();
        if (status < 200 || status >= 300) {
            throw new IOException("HTTP " + status);
        }
        return connection.getInputStream();
    }

    private static String read(InputStream in) throws IOException {
        try (InputStream stream = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = stream.read(buffer)) != -1) {
                out.write(buffer, 0, count);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
