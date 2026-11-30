package ai.jabrig.android;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.connector.Connector;
import ai.jabrig.core.connector.EmailConnector;
import ai.jabrig.core.connector.TelegramConnector;
import ai.jabrig.core.connector.WhatsAppConnector;
import ai.jabrig.core.feedback.FeedbackKind;
import ai.jabrig.core.feedback.FeedbackSystem;
import ai.jabrig.core.identity.IdentityMode;
import ai.jabrig.core.llm.NineRouterProvider;
import ai.jabrig.core.memory.MemoryCache;
import ai.jabrig.core.persona.PersonaProfile;
import ai.jabrig.core.soul.SoulConfiguration;
import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class MainActivity extends android.app.Activity {

    private static final int REQ_CAMERA = 11;
    private static final int REQ_GALLERY = 12;

    private JabrigEngine engine;
    private AndroidPlatformAdapter adapter;
    private AndroidBridge bridge;
    private TextView output;
    private EditText input;
    private EditText targetInput;
    private Spinner modeSpinner;
    private Spinner personaSpinner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Jabrig AI");

        SharedPreferences prefs = getSharedPreferences(SettingsActivity.PREFS, MODE_PRIVATE);
        engine = new JabrigEngine(
                new NineRouterProvider(
                        prefs.getString(SettingsActivity.BASE_URL, "http://127.0.0.1:20130/v1"),
                        prefs.getString(SettingsActivity.API_KEY, ""),
                        prefs.getString(SettingsActivity.MODEL, "my9model-free"),
                        Duration.ofSeconds(4)),
                new SoulConfiguration(), new FeedbackSystem(),
                new MemoryCache(500, Duration.ofHours(1)));
        adapter = new AndroidPlatformAdapter(this);
        List<Connector> connectors = new ArrayList<>(List.of(
                TelegramConnector.fromEnvironment(),
                EmailConnector.fromEnvironment(),
                WhatsAppConnector.fromEnvironment()));
        bridge = new AndroidBridge(engine, adapter, connectors);

        buildUi();
        requestPermissions(new String[]{Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO}, 1);
    }

    private void buildUi() {
        output = new TextView(this);
        output.setTextIsSelectable(true);
        output.setText("Jabrig AI siap. Ketik pesan atau pakai tombol suara.");

        input = new EditText(this);
        input.setHint("Tulis pesan...");

        modeSpinner = spinner(names(IdentityMode.values()));
        personaSpinner = spinner(names(PersonaProfile.values()));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = 20;
        root.setPadding(pad, pad, pad, pad);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(output, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 420));
        root.addView(scroll);
        root.addView(input);
        root.addView(spinnerRow(modeSpinner, personaSpinner));

        LinearLayout actions = row();
        actions.addView(button("Kirim", () -> runAsync(() -> bridge.submitWith(
                input.getText().toString(),
                String.valueOf(modeSpinner.getSelectedItem()),
                String.valueOf(personaSpinner.getSelectedItem())))));
        actions.addView(button("Bicara", () -> runAsync(bridge::listenAndSubmit)));
        actions.addView(button("Baca Pesan", () -> runAsync(bridge::readMessages)));
        root.addView(actions);

        LinearLayout volume = row();
        volume.addView(button("Volume +", () -> bridge.volume("naik")));
        volume.addView(button("Volume -", () -> bridge.volume("turun")));
        volume.addView(button("Mute", () -> bridge.volume("mute")));
        volume.addView(button("Unmute", () -> bridge.volume("unmute")));
        root.addView(volume);

        LinearLayout media = row();
        media.addView(button("Foto", this::pickPhoto));
        for (FeedbackKind kind : FeedbackKind.values()) {
            media.addView(button(kind.emoji, () -> bridge.feedback(kind)));
        }
        root.addView(media);

        targetInput = new EditText(this);
        targetInput.setHint("Nomor / email tujuan");
        LinearLayout connectors = row();
        connectors.addView(targetInput);
        connectors.addView(button("Telegram", () -> runAsync(() -> bridge.connectorText(
                "telegram", targetInput.getText().toString(), input.getText().toString()))));
        connectors.addView(button("Email", () -> runAsync(() -> bridge.connectorText(
                "email", targetInput.getText().toString(), input.getText().toString()))));
        connectors.addView(button("WhatsApp", () -> runAsync(() -> bridge.connectorText(
                "whatsapp", targetInput.getText().toString(), input.getText().toString()))));
        root.addView(connectors);

        LinearLayout settings = row();
        settings.addView(button("Notifikasi", () ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        settings.addView(button("Pengaturan", () ->
                startActivity(new Intent(this, SettingsActivity.class))));
        root.addView(settings);

        setContentView(root);
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private LinearLayout spinnerRow(Spinner mode, Spinner persona) {
        LinearLayout row = row();
        row.addView(mode);
        row.addView(persona);
        return row;
    }

    private Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values));
        return spinner;
    }

    private Button button(String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(v -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                append("Error: " + e.getMessage());
            }
        });
        return button;
    }

    private void pickPhoto() {
        Intent camera = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (camera.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(camera, REQ_CAMERA);
            return;
        }
        Intent gallery = new Intent(Intent.ACTION_GET_CONTENT);
        gallery.setType("image/*");
        startActivityForResult(gallery, REQ_GALLERY);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            return;
        }
        try {
            File target = new File(getCacheDir(), "jabrig-photo.jpg");
            if (requestCode == REQ_CAMERA && data.getExtras() != null) {
                Bitmap bitmap = (Bitmap) data.getExtras().get("data");
                if (bitmap == null) {
                    return;
                }
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, bytes);
                try (FileOutputStream out = new FileOutputStream(target)) {
                    out.write(bytes.toByteArray());
                }
            } else if (requestCode == REQ_GALLERY) {
                Uri uri = data.getData();
                if (uri == null) {
                    return;
                }
                try (InputStream in = getContentResolver().openInputStream(uri);
                     FileOutputStream out = new FileOutputStream(target)) {
                    if (in == null) {
                        return;
                    }
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                    }
                }
            } else {
                return;
            }
            adapter.setPhotoPath(target.getAbsolutePath());
            runAsync(() -> bridge.photo(input.getText().toString()));
        } catch (Exception e) {
            append("Foto gagal: " + e.getMessage());
        }
    }

    private void runAsync(java.util.function.Supplier<String> supplier) {
        new Thread(() -> {
            try {
                String result = supplier.get();
                runOnUiThread(() -> append(result));
            } catch (RuntimeException e) {
                runOnUiThread(() -> append("Error: " + e.getMessage()));
            }
        }, "jabrig-engine").start();
    }

    private void append(String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        output.append("\n\n" + text);
    }

    private static String[] names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toArray(String[]::new);
    }
}
