package ai.jabrig.android;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

public final class SettingsActivity extends Activity {

    public static final String PREFS = "jabrig_settings";
    public static final String BASE_URL = "llm_base_url";
    public static final String API_KEY = "llm_api_key";
    public static final String MODEL = "llm_model";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Pengaturan Jabrig AI");

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        EditText base = field("Base URL", prefs.getString(BASE_URL, "http://127.0.0.1:20130/v1"));
        EditText key = field("API Key", prefs.getString(API_KEY, ""));
        EditText model = field("Model", prefs.getString(MODEL, "my9model-free"));

        Button save = new Button(this);
        save.setText("Simpan");
        save.setOnClickListener(v -> {
            prefs.edit()
                    .putString(BASE_URL, base.getText().toString().trim())
                    .putString(API_KEY, key.getText().toString().trim())
                    .putString(MODEL, model.getText().toString().trim())
                    .apply();
            Toast.makeText(this, "Pengaturan tersimpan", Toast.LENGTH_SHORT).show();
            finish();
        });

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = 24;
        layout.setPadding(pad, pad, pad, pad);
        layout.addView(base);
        layout.addView(key);
        layout.addView(model);
        layout.addView(save);
        setContentView(layout);
    }

    private EditText field(String hint, String value) {
        EditText edit = new EditText(this);
        edit.setHint(hint);
        edit.setText(value);
        return edit;
    }
}
