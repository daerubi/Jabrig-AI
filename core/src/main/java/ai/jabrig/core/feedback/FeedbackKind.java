package ai.jabrig.core.feedback;

public enum FeedbackKind {
    THUMBS_UP("👍"),
    THUMBS_DOWN("👎"),
    NEUTRAL("😐"),
    ENERGY("⚡"),
    FLOW("🌸"),
    LAUGH("😂"),
    BUSINESS("💼");

    public final String emoji;

    FeedbackKind(String emoji) {
        this.emoji = emoji;
    }
}
