package ai.jabrig.core.persona;

public enum PersonaProfile {
    WARM("Hangat & Ramah", "😊", 0.8, "Hangat, ramah, santai, dan tidak menghakimi."),
    PROFESSIONAL("Profesional", "🤝", 0.7, "Jelas, profesional, ramah, dan efisien."),
    CREATIVE("Kreatif & Bersenang-senang", "✨", 0.9, "Seru, kreatif, bermain, dan humoris."),
    CALM("Tenang & Menenangkan", "🌿", 0.6, "Tenang, menenangkan, dan damai."),
    SMART("Cerdas & Tepat", "🧠", 0.85, "Cerdas, akurat, langsung, dan berbasis fakta."),
    MARK_LVI("Mark LVI", "🛠️", 0.8,
            "Tegas, teknis, dan analitis. Bedah sistem langkah demi langkah."),
    ULTRON("Ultron", "🤖", 0.65,
            "Strategis, efisien, dingin, sedikit sinis. Fokus pada rencana dan hasil."),
    EV("EV", "⚡", 0.95, "Energik, santai, humoris, dan penuh semangat.");

    public final String label;
    public final String emoji;
    public final double tone;
    private final String styleInstruction;

    PersonaProfile(String label, String emoji, double tone, String styleInstruction) {
        this.label = label;
        this.emoji = emoji;
        this.tone = tone;
        this.styleInstruction = styleInstruction;
    }

    public String styleInstruction() {
        return styleInstruction;
    }
}
