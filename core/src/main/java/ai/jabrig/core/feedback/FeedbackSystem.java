package ai.jabrig.core.feedback;

import java.util.Arrays;
import java.util.stream.Collectors;

public final class FeedbackSystem {

    private FeedbackMode mode = FeedbackMode.IMMEDIATE;
    private double adjustment;

    public void record(FeedbackKind kind) {
        if (kind == null) {
            return;
        }
        double delta = switch (kind) {
            case THUMBS_UP, ENERGY, FLOW, LAUGH, BUSINESS -> 0.05;
            case THUMBS_DOWN -> -0.05;
            case NEUTRAL -> 0.0;
        };
        adjustment = Math.max(-0.2, Math.min(0.2, adjustment + delta));
    }

    public FeedbackMode mode() {
        return mode;
    }

    public void setMode(FeedbackMode mode) {
        this.mode = mode == null ? FeedbackMode.DISABLED : mode;
    }

    public String hint() {
        if (mode == FeedbackMode.DISABLED) {
            return "";
        }
        return Arrays.stream(FeedbackKind.values())
                .map(kind -> kind.emoji)
                .collect(Collectors.joining(" "));
    }

    public double adjustment() {
        return adjustment;
    }
}
