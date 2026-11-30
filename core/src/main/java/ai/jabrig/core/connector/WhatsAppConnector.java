package ai.jabrig.core.connector;

import com.google.gson.JsonObject;

import java.util.List;

public final class WhatsAppConnector implements Connector {

    private final String token;
    private final String phoneId;
    private final String baseUrl;

    public WhatsAppConnector(String token, String phoneId, String baseUrl) {
        this.token = token == null ? "" : token.trim();
        this.phoneId = phoneId == null ? "" : phoneId.trim();
        this.baseUrl = baseUrl == null || baseUrl.isBlank()
                ? "https://graph.facebook.com/v20.0"
                : baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public static WhatsAppConnector fromEnvironment() {
        return new WhatsAppConnector(System.getenv("JABRIG_WA_TOKEN"),
                System.getenv("JABRIG_WA_PHONE_ID"), System.getenv("JABRIG_WA_BASE_URL"));
    }

    @Override
    public String id() {
        return "whatsapp";
    }

    @Override
    public boolean isConfigured() {
        return !token.isEmpty() && !phoneId.isEmpty();
    }

    @Override
    public ConnectorResult send(String target, String text, List<String> photoPaths) {
        if (!isConfigured()) {
            return new ConnectorResult(false,
                    "WhatsApp belum dikonfigurasi. Set JABRIG_WA_TOKEN dan JABRIG_WA_PHONE_ID.");
        }
        try {
            JsonObject body = new JsonObject();
            body.addProperty("messaging_product", "whatsapp");
            body.addProperty("to", target);
            if (photoPaths != null && !photoPaths.isEmpty()) {
                body.addProperty("type", "image");
                JsonObject image = new JsonObject();
                image.addProperty("link", photoPaths.get(0));
                image.addProperty("caption", text == null ? "" : text);
                body.add("image", image);
            } else {
                body.addProperty("type", "text");
                JsonObject textBody = new JsonObject();
                textBody.addProperty("body", text == null ? "" : text);
                body.add("text", textBody);
            }
            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder(
                            java.net.URI.create(baseUrl + "/" + phoneId + "/messages"))
                    .timeout(java.time.Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
            java.net.http.HttpClient.newHttpClient()
                    .send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
            return new ConnectorResult(true, "WhatsApp: pesan terkirim ke " + target);
        } catch (Exception e) {
            return new ConnectorResult(false, "WhatsApp gagal mengirim: " + e.getMessage());
        }
    }

    @Override
    public ConnectorResult receive() {
        if (!isConfigured()) {
            return new ConnectorResult(false,
                    "WhatsApp belum dikonfigurasi. Set JABRIG_WA_TOKEN dan JABRIG_WA_PHONE_ID.");
        }
        return new ConnectorResult(true, "WhatsApp: pembacaan pesan memakai webhook Cloud API.");
    }
}
