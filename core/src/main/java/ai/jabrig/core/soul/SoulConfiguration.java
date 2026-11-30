package ai.jabrig.core.soul;

public final class SoulConfiguration {

    public enum MessageStyle {
        SANTAI, EMPATIK, TEGAS, SISTEMATIS, SABAR, KRITIS, IMAJINATIF, PROFESIONAL
    }

    private MessageStyle messageStyle = MessageStyle.SANTAI;
    private int humor = 2;
    private boolean formalTone = false;
    private boolean useEmoji = true;
    private boolean empathy = true;
    private boolean informalPronouns = true;
    private String language = "id";
    private String prefix = "Berikut analisis saya: ";
    private String suffix = " — Semangat!";
    private double tone = 0.9;

    public MessageStyle getMessageStyle() {
        return messageStyle;
    }

    public void setMessageStyle(MessageStyle messageStyle) {
        this.messageStyle = messageStyle;
    }

    public int getHumor() {
        return humor;
    }

    public void setHumor(int humor) {
        if (humor < 0 || humor > 3) {
            throw new IllegalArgumentException("Humor harus antara 0 dan 3");
        }
        this.humor = humor;
    }

    public boolean isFormalTone() {
        return formalTone;
    }

    public void setFormalTone(boolean formalTone) {
        this.formalTone = formalTone;
    }

    public boolean isUseEmoji() {
        return useEmoji;
    }

    public void setUseEmoji(boolean useEmoji) {
        this.useEmoji = useEmoji;
    }

    public boolean isEmpathy() {
        return empathy;
    }

    public void setEmpathy(boolean empathy) {
        this.empathy = empathy;
    }

    public boolean isInformalPronouns() {
        return informalPronouns;
    }

    public void setInformalPronouns(boolean informalPronouns) {
        this.informalPronouns = informalPronouns;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getPrefix() {
        return prefix;
    }

    public void setPrefix(String prefix) {
        this.prefix = prefix;
    }

    public String getSuffix() {
        return suffix;
    }

    public void setSuffix(String suffix) {
        this.suffix = suffix;
    }

    public double getTone() {
        return tone;
    }

    public void setTone(double tone) {
        this.tone = tone;
    }
}
