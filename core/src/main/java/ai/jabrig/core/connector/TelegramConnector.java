package ai.jabrig.core.connector;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.List;

public final class TelegramConnector implements Connector {

    private final String token;
    private final String baseUrl;

    public TelegramConnector(String token, String baseUrl) {
        this.token = token == null ? "" : token.trim();
        this.baseUrl = baseUrl == null || baseUrl.isBlank()
                ? "https://api.telegram.org/bot" + this.token
                : baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public static TelegramConnector fromEnvironment() {
        String token = System.getenv("JABRIG_TELEGRAM_TOKEN");
        return new TelegramConnector(token == null ? "" : token.trim(),
                "https://api.telegram.org/bot" + (token == null ? "" : token.trim()));
    }

    public String allowedChats() {
        String raw = System.getenv("JABRIG_ALLOWED_CHATS");
        return raw == null || raw.isBlank() ? "7690370088" : raw.trim();
    }

    @Override
    public String id() {
        return "telegram";
    }

    @Override
    public boolean isConfigured() {
        return !token.isBlank();
    }

    @Override
    public ConnectorResult send(String target, String text, List<String> photoPaths) {
        if (!isConfigured()) {
            return new ConnectorResult(false, "Telegram belum dikonfigurasi. Set JABRIG_TELEGRAM_TOKEN.");
        }
        try {
            JsonObject message = new JsonObject();
            message.addProperty("chat_id", target);
            message.addProperty("text", text == null ? "" : text);
            HttpJson.post(baseUrl + "/sendMessage", message.toString());
            if (photoPaths != null) {
                for (String path : photoPaths) {
                    JsonObject photo = new JsonObject();
                    photo.addProperty("chat_id", target);
                    photo.addProperty("photo", path);
                    photo.addProperty("caption", text == null ? "" : text);
                    HttpJson.post(baseUrl + "/sendPhoto", photo.toString());
                }
            }
            return new ConnectorResult(true, "Telegram: pesan terkirim");
        } catch (Exception e) {
            return new ConnectorResult(false, "Telegram gagal mengirim: " + e.getMessage());
        }
    }

    @Override
    public ConnectorResult receive() {
        if (!isConfigured()) {
            return new ConnectorResult(false, "Telegram belum dikonfigurasi. Set JABRIG_TELEGRAM_TOKEN.");
        }
        try {
            JsonObject root = JsonParser.parseString(HttpJson.get(baseUrl + "/getUpdates"))
                    .getAsJsonObject();
            JsonArray result = root.getAsJsonArray("result");
            int count = result == null ? 0 : result.size();
            return new ConnectorResult(true, "Telegram: " + count + " pembaruan masuk");
        } catch (Exception e) {
            return new ConnectorResult(false, "Telegram gagal membaca: " + e.getMessage());
        }
    }
}
