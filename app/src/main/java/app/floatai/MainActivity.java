package app.floatai;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int TEXT = InputType.TYPE_CLASS_TEXT;
    private static final int SECRET = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    private static final int MULTI = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
    private static final int NUMBER = InputType.TYPE_CLASS_NUMBER;

    private static final String NOTICE =
        "Saat Agent AI berjalan, teks layar (kecuali kolom password dan aplikasi yang diblokir) dikirim ke penyedia AI "
        + "yang Anda pilih di bawah, memakai kunci Anda. Jika tangkapan layar diaktifkan, gambar layar juga dikirim. "
        + "Pada layanan gratis, penyedia dapat memakai data tersebut sesuai ketentuannya. "
        + "Ketuk bubble merah kapan saja untuk menghentikan agent seketika.";

    private SharedPreferences p;
    private EditText key, model, gkey, gmodel, goal, excluded, maxSteps, delay;
    private RadioButton rbGemini;
    private CheckBox vision;
    private TextView logView;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private TextView label(LinearLayout root, String text, boolean header) {
        TextView t = new TextView(this);
        t.setText(text);
        if (header) {
            t.setTextSize(18);
            t.setTypeface(null, Typeface.BOLD);
            t.setPadding(0, dp(20), 0, dp(4));
        } else {
            t.setPadding(0, dp(10), 0, dp(2));
        }
        root.addView(t);
        return t;
    }

    private EditText field(LinearLayout root, String hint, String value, int inputType) {
        label(root, hint, false);
        EditText e = new EditText(this);
        e.setInputType(inputType);
        e.setText(value);
        if ((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) e.setMinLines(2);
        root.addView(e);
        return e;
    }

    private Button button(LinearLayout root, String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        root.addView(b);
        return b;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = getSharedPreferences("cfg", MODE_PRIVATE);

        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        sv.addView(root);

        TextView notice = new TextView(this);
        notice.setText(NOTICE);
        root.addView(notice);

        label(root, "Penyedia AI", true);
        RadioGroup rg = new RadioGroup(this);
        RadioButton rbAnthropic = new RadioButton(this);
        rbAnthropic.setText("Anthropic (Claude)");
        rbGemini = new RadioButton(this);
        rbGemini.setText("Google Gemini");
        rg.addView(rbAnthropic);
        rg.addView(rbGemini);
        root.addView(rg);
        if ("gemini".equals(p.getString("provider", "anthropic"))) rbGemini.setChecked(true);
        else rbAnthropic.setChecked(true);

        label(root, "Koneksi AI", true);
        gkey = field(root, "Kunci API Gemini (dari aistudio.google.com)", p.getString("gkey", ""), SECRET);
        gmodel = field(root, "Model Gemini", p.getString("gmodel", AiClient.GEMINI_DEFAULT_MODEL), TEXT);
        key = field(root, "Kunci API Anthropic", p.getString("key", ""), SECRET);
        model = field(root, "Model Anthropic", p.getString("model", AiClient.DEFAULT_MODEL), TEXT);
        button(root, "Uji koneksi API", v -> testConnection());

        label(root, "Tugas agent", true);
        goal = field(root, "Tujuan (contoh: buka Chrome dan cari cuaca besok)", p.getString("goal", ""), MULTI);
        excluded = field(root, "Paket tambahan yang diblokir (pisahkan koma)", p.getString("excluded", ""), TEXT);

        label(root, "Batas & perilaku", true);
        maxSteps = field(root, "Maks langkah (5–100)", String.valueOf(p.getInt("maxSteps", 30)), NUMBER);
        delay = field(root, "Jeda antar langkah (ms, 500–10000)", String.valueOf(p.getInt("delay", 1500)), NUMBER);
        vision = new CheckBox(this);
        vision.setText("Kirim tangkapan layar jika elemen UI sedikit (lebih akurat, lebih mahal)");
        vision.setChecked(p.getBoolean("vision", true));
        root.addView(vision);

        button(root, "Simpan", v -> save());
        button(root, "Aktifkan layanan aksesibilitas FloatAI",
            v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        label(root, "Log agent", true);
        logView = new TextView(this);
        logView.setTextIsSelectable(true);
        root.addView(logView);
        button(root, "Segarkan log", v -> refreshLog());
        button(root, "Hapus log", v -> { AgentLog.clear(); refreshLog(); });

        setContentView(sv);
        refreshLog();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshLog();
    }

    private static int parse(EditText e, int def) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (NumberFormatException ex) { return def; }
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private void save() {
        p.edit()
            .putString("provider", rbGemini.isChecked() ? "gemini" : "anthropic")
            .putString("key", key.getText().toString().trim())
            .putString("model", model.getText().toString().trim())
            .putString("gkey", gkey.getText().toString().trim())
            .putString("gmodel", gmodel.getText().toString().trim())
            .putString("goal", goal.getText().toString().trim())
            .putString("excluded", excluded.getText().toString().trim())
            .putInt("maxSteps", clamp(parse(maxSteps, 30), 5, 100))
            .putInt("delay", clamp(parse(delay, 1500), 500, 10000))
            .putBoolean("vision", vision.isChecked())
            .apply();
        toast("Tersimpan");
    }

    private void testConnection() {
        save();
        if (AiClient.activeKey(p).isEmpty()) { toast("Isi kunci API untuk penyedia yang dipilih"); return; }
        toast("Menguji koneksi " + AiClient.providerName(p) + "...");
        new Thread(() -> {
            String msg;
            try {
                String r = AiClient.ask(p, "Balas hanya dengan kata OK.", "ping", null, 10);
                msg = "Terhubung. Balasan: " + r;
            } catch (Exception e) {
                msg = "Gagal: " + e.getMessage();
            }
            final String fin = msg;
            runOnUiThread(() -> Toast.makeText(this, fin, Toast.LENGTH_LONG).show());
        }).start();
    }

    private void refreshLog() {
        if (logView != null) logView.setText(AgentLog.dump());
    }
}
