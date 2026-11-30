package ai.jabrig.core.platform;

public interface PlatformAdapter {
    void speak(String text);

    String listen();

    String readLatestMessage();

    void setVolume(double level01);

    void adjustVolume(double delta01);

    void mute();

    void unmute();

    String pickPhoto();

    String captionPhoto(String path, String caption);
}
