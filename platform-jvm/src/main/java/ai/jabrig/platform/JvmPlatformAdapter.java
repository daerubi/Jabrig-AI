package ai.jabrig.platform;

import ai.jabrig.core.platform.PlatformAdapter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class JvmPlatformAdapter implements PlatformAdapter {

    protected int launchedProcesses;

    private double lastVolume = 0.5;

    public static double clamp(double level01) {
        if (Double.isNaN(level01)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, level01));
    }

    public static List<String> volumeCommand(double level01, boolean hasPactl) {
        int percent = (int) Math.round(clamp(level01) * 100);
        return hasPactl
                ? List.of("pactl", "set-sink-volume", "@DEFAULT_SINK@", percent + "%")
                : List.of("amixer", "sset", "Master", percent + "%");
    }

    public static List<String> buildSpeakCommand(String text, boolean hasEspeak) {
        return hasEspeak
                ? List.of("espeak", "-s", "150", text)
                : List.of("spd-say", text);
    }

    @Override
    public void speak(String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        run(buildSpeakCommand(text, commandExists("espeak")));
    }

    @Override
    public String listen() {
        String command = System.getenv("JABRIG_STT_COMMAND");
        if (command == null || command.isBlank()) {
            return "";
        }
        List<String> parts = new ArrayList<>(List.of(command.trim().split("\\s+")));
        return executeAndRead(parts);
    }

    @Override
    public String readLatestMessage() {
        return "";
    }

    @Override
    public void setVolume(double level01) {
        lastVolume = clamp(level01);
        run(volumeCommand(lastVolume, commandExists("pactl")));
    }

    @Override
    public void adjustVolume(double delta01) {
        setVolume(lastVolume + delta01);
    }

    @Override
    public void mute() {
        run(volumeCommand(0.0, commandExists("pactl")));
    }

    @Override
    public void unmute() {
        setVolume(lastVolume);
    }

    @Override
    public String pickPhoto() {
        String path = System.getenv("JABRIG_PHOTO_PATH");
        return path == null ? "" : path.trim();
    }

    @Override
    public String captionPhoto(String path, String caption) {
        if (path == null || path.isBlank()) {
            return "Belum ada foto yang dipilih.";
        }
        Path photo = Path.of(path);
        if (Files.isRegularFile(photo)) {
            try {
                Files.writeString(Path.of(path + ".caption.txt"),
                        caption == null ? "" : caption, StandardCharsets.UTF_8);
            } catch (IOException ignored) {
                // caption file is best-effort; the caption is still returned
            }
        }
        return path + " — " + (caption == null ? "" : caption);
    }

    protected void run(List<String> command) {
        launchedProcesses++;
        executeAndRead(command);
    }

    private static String executeAndRead(List<String> command) {
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            process.waitFor();
            return output.trim();
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return "";
        }
    }

    private static boolean commandExists(String name) {
        String path = System.getenv("PATH");
        if (path == null) {
            return false;
        }
        for (String directory : path.split(":")) {
            if (Files.isExecutable(Path.of(directory, name))) {
                return true;
            }
        }
        return false;
    }
}
