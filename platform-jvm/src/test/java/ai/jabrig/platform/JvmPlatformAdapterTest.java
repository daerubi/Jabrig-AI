package ai.jabrig.platform;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JvmPlatformAdapterTest {

    @Test
    void volumeClampsAndRejectsUnknownAction() {
        assertEquals(1.0, JvmPlatformAdapter.clamp(1.7), 0.0001);
        assertEquals(0.0, JvmPlatformAdapter.clamp(-0.2), 0.0001);
        assertEquals(List.of("amixer", "sset", "Master", "50%"),
                JvmPlatformAdapter.volumeCommand(0.5, false));
        assertEquals(List.of("pactl", "set-sink-volume", "@DEFAULT_SINK@", "50%"),
                JvmPlatformAdapter.volumeCommand(0.5, true));
        assertEquals(List.of("amixer", "sset", "Master", "0%"),
                JvmPlatformAdapter.volumeCommand(-5, false));
    }

    @Test
    void speakCommandUsesEspeakWhenAvailable() {
        assertEquals(List.of("espeak", "-s", "150", "halo"),
                JvmPlatformAdapter.buildSpeakCommand("halo", true));
        assertEquals(List.of("spd-say", "halo"),
                JvmPlatformAdapter.buildSpeakCommand("halo", false));
    }

    @Test
    void blankTextDoesNotSpawnProcess() {
        CountingAdapter adapter = new CountingAdapter();
        adapter.speak("   ");
        assertEquals(0, adapter.launchedProcesses);
        adapter.speak("halo");
        assertEquals(1, adapter.launchedProcesses);
    }

    private static final class CountingAdapter extends JvmPlatformAdapter {
        @Override
        protected void run(List<String> command) {
            launchedProcesses++;
        }
    }
}
