package ai.jabrig.android;

import ai.jabrig.core.platform.PlatformAdapter;
import android.app.Activity;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;

import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class AndroidPlatformAdapter implements PlatformAdapter {

    private final Activity activity;
    private final AudioManager audioManager;
    private TextToSpeech tts;
    private String photoPath = "";
    private double lastVolume = 0.5;

    public AndroidPlatformAdapter(Activity activity) {
        this.activity = activity;
        this.audioManager = (AudioManager) activity.getSystemService(Activity.AUDIO_SERVICE);
    }

    public void setPhotoPath(String path) {
        this.photoPath = path == null ? "" : path;
    }

    @Override
    public void speak(String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        if (tts == null) {
            tts = new TextToSpeech(activity, status -> {
                if (status == TextToSpeech.SUCCESS) {
                    tts.setLanguage(new Locale("id"));
                }
            });
        }
        tts.speak(text, TextToSpeech.QUEUE_ADD, null, "jabrig-" + System.nanoTime());
    }

    @Override
    public String listen() {
        CountDownLatch latch = new CountDownLatch(1);
        String[] heard = {""};
        activity.runOnUiThread(() -> {
            SpeechRecognizer recognizer = SpeechRecognizer.createSpeechRecognizer(activity);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override
                public void onReadyForSpeech(Bundle params) {
                }

                @Override
                public void onBeginningOfSpeech() {
                }

                @Override
                public void onRmsChanged(float rmsDb) {
                }

                @Override
                public void onBufferReceived(byte[] buffer) {
                }

                @Override
                public void onEndOfSpeech() {
                }

                @Override
                public void onError(int error) {
                    latch.countDown();
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        heard[0] = matches.get(0);
                    }
                    latch.countDown();
                }

                @Override
                public void onPartialResults(Bundle partialResults) {
                }

                @Override
                public void onEvent(int eventType, Bundle params) {
                }
            });
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID");
            recognizer.startListening(intent);
        });
        try {
            latch.await(6, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return heard[0];
    }

    @Override
    public String readLatestMessage() {
        return JabrigNotificationListener.lastNotification;
    }

    @Override
    public void setVolume(double level01) {
        lastVolume = Math.max(0.0, Math.min(1.0, level01));
        if (audioManager != null) {
            int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC,
                    (int) Math.round(max * lastVolume), 0);
        }
    }

    @Override
    public void adjustVolume(double delta01) {
        setVolume(lastVolume + delta01);
    }

    @Override
    public void mute() {
        setVolume(0.0);
    }

    @Override
    public void unmute() {
        setVolume(lastVolume == 0.0 ? 0.5 : lastVolume);
    }

    @Override
    public String pickPhoto() {
        return photoPath;
    }

    @Override
    public String captionPhoto(String path, String caption) {
        if (path == null || path.isBlank()) {
            return "Belum ada foto yang dipilih.";
        }
        return path + " — " + (caption == null ? "" : caption);
    }
}
