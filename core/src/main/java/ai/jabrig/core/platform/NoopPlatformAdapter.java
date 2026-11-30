package ai.jabrig.core.platform;

public final class NoopPlatformAdapter implements PlatformAdapter {

    @Override
    public void speak(String text) {
    }

    @Override
    public String listen() {
        return "";
    }

    @Override
    public String readLatestMessage() {
        return "";
    }

    @Override
    public void setVolume(double level01) {
    }

    @Override
    public void adjustVolume(double delta01) {
    }

    @Override
    public void mute() {
    }

    @Override
    public void unmute() {
    }

    @Override
    public String pickPhoto() {
        return "";
    }

    @Override
    public String captionPhoto(String path, String caption) {
        return "";
    }
}
