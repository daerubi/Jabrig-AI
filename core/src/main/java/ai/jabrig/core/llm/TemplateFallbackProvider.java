package ai.jabrig.core.llm;

public final class TemplateFallbackProvider implements LlmProvider {

    @Override
    public String complete(String systemPrompt, String userMessage) {
        String text = userMessage == null ? "" : userMessage.trim();
        if (text.length() > 120) {
            text = text.substring(0, 120) + "...";
        }
        String hint = "Coba ringkas langkah praktisnya dan saya bantu lanjutkan.";
        if (systemPrompt != null && systemPrompt.contains("mentor produktivitas")) {
            hint = "Pecah jadi langkah praktis, timbang pro-kontra, lalu tentukan satu tindakan pertama.";
        }
        return "Saya menangani pesanmu: \"" + text + "\". " + hint
                + " Nomor ini balasan template karena layanan AI tidak tersedia.";
    }
}
