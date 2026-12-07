package app.floatai;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Panggilan ke Anthropic Messages API atau Google Gemini API. Kunci API diisi pengguna (tidak ditanam di kode). */
final class AiClient {
    private AiClient() {}

    static final String DEFAULT_MODEL = "claude-sonnet-5-5";
    static final String GEMINI_DEFAULT_MODEL = "gemini-3.6-flash";
    private static final long[] RETRY_DELAYS = {2000L, 5000L};

    // ---------- pilihan penyedia (disimpan di SharedPreferences "cfg") ----------
    static boolean isGemini(SharedPreferences p) { return "gemini".equals(p.getString("provider", "anthropic")); }

    static String providerName(SharedPreferences p) { return isGemini(p) ? "Google Gemini" : "Anthropic"; }

    static String activeKey(SharedPreferences p) {
        return (isGemini(p) ? p.getString("gkey", "") : p.getString("key", "")).trim();
    }

    static String activeModel(SharedPreferences p) {
        String m = (isGemini(p) ? p.getString("gmodel", "") : p.getString("model", "")).trim();
        if (!m.isEmpty()) return m;
        return isGemini(p) ? GEMINI_DEFAULT_MODEL : DEFAULT_MODEL;
    }

    /** Panggil penyedia yang sedang aktif. */
    static String ask(SharedPreferences p, String system, String user, String imageJpegB64, int maxTokens)
            throws Exception {
        if (isGemini(p)) return askGemini(activeKey(p), activeModel(p), system, user, imageJpegB64, maxTokens);
        return ask(activeKey(p), activeModel(p), system, user, imageJpegB64, maxTokens);
    }

    // ---------- Anthropic ----------
    /**
     * @param imageJpegB64 gambar JPEG ber-base64 (boleh null)
     */
    static String ask(String apiKey, String model, String system, String user, String imageJpegB64, int maxTokens)
            throws Exception {
        JSONArray content = new JSONArray();
        if (imageJpegB64 != null) {
            content.put(new JSONObject()
                .put("type", "image")
                .put("source", new JSONObject()
                    .put("type", "base64")
                    .put("media_type", "image/jpeg")
                    .put("data", imageJpegB64)));
        }
        content.put(new JSONObject().put("type", "text").put("text", user));

        JSONObject body = new JSONObject()
            .put("model", model)
            .put("max_tokens", maxTokens)
            .put("system", system)
            .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", content)));

        Resp r = send("https://api.anthropic.com/v1/messages",
            new String[][] {{"x-api-key", apiKey}, {"anthropic-version", "2023-06-01"}},
            body.toString().getBytes(StandardCharsets.UTF_8));
        if (r.code < 200 || r.code >= 300) throw new Exception("HTTP " + r.code + " " + errorText(r.body));

        JSONArray arr = new JSONObject(r.body).getJSONArray("content");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject b = arr.getJSONObject(i);
            if ("text".equals(b.optString("type"))) out.append(b.optString("text"));
        }
        return out.toString().trim();
    }

    // ---------- Google Gemini ----------
    static String askGemini(String apiKey, String model, String system, String user, String imageJpegB64,
                            int maxTokens) throws Exception {
        JSONArray parts = new JSONArray();
        if (imageJpegB64 != null) {
            parts.put(new JSONObject().put("inline_data",
                new JSONObject().put("mime_type", "image/jpeg").put("data", imageJpegB64)));
        }
        parts.put(new JSONObject().put("text", user));

        JSONObject body = new JSONObject()
            .put("system_instruction", new JSONObject().put("parts",
                new JSONArray().put(new JSONObject().put("text", system))))
            .put("contents", new JSONArray().put(new JSONObject().put("role", "user").put("parts", parts)))
            // model Gemini baru bisa memakai sebagian anggaran token untuk berpikir, jadi beri ruang lebih
            .put("generationConfig", new JSONObject().put("maxOutputTokens", Math.max(maxTokens, 1024)));

        Resp r = send("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent",
            new String[][] {{"x-goog-api-key", apiKey}},
            body.toString().getBytes(StandardCharsets.UTF_8));
        if (r.code < 200 || r.code >= 300) throw new Exception("HTTP " + r.code + " " + errorText(r.body));

        JSONObject root = new JSONObject(r.body);
        JSONArray cands = root.optJSONArray("candidates");
        if (cands == null || cands.length() == 0) {
            String why = root.optJSONObject("promptFeedback") != null
                ? root.getJSONObject("promptFeedback").optString("blockReason", "") : "";
            throw new Exception("Respons kosong" + (why.isEmpty() ? "" : " (" + why + ")"));
        }
        JSONObject c0 = cands.getJSONObject(0).optJSONObject("content");
        JSONArray ps = c0 == null ? null : c0.optJSONArray("parts");
        StringBuilder out = new StringBuilder();
        if (ps != null) {
            for (int i = 0; i < ps.length(); i++) {
                JSONObject b = ps.getJSONObject(i);
                if (!b.optBoolean("thought", false) && b.has("text")) out.append(b.optString("text"));
            }
        }
        return out.toString().trim();
    }

    // ---------- HTTP bersama ----------
    private static final class Resp {
        final int code;
        final String body;
        Resp(int code, String body) { this.code = code; this.body = body; }
    }

    /** POST JSON dengan retry otomatis untuk 429/5xx. */
    private static Resp send(String url, String[][] headers, byte[] payload) throws Exception {
        Resp r;
        for (int attempt = 0; ; attempt++) {
            r = post(url, headers, payload);
            boolean retryable = r.code == 429 || r.code == 529 || r.code >= 500;
            if (!retryable || attempt >= RETRY_DELAYS.length) return r;
            Thread.sleep(RETRY_DELAYS[attempt]);
        }
    }

    private static Resp post(String url, String[][] headers, byte[] payload) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(15000);
            c.setReadTimeout(60000);
            c.setDoOutput(true);
            c.setRequestProperty("content-type", "application/json");
            for (String[] h : headers) c.setRequestProperty(h[0], h[1]);
            try (OutputStream os = c.getOutputStream()) {
                os.write(payload);
            }
            int code = c.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (is != null) {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line).append('\n');
                }
            }
            return new Resp(code, sb.toString());
        } finally {
            c.disconnect();
        }
    }

    private static String errorText(String raw) {
        String msg;
        try {
            msg = new JSONObject(raw).getJSONObject("error").optString("message", raw);
        } catch (Exception e) {
            msg = raw;
        }
        return msg.length() > 200 ? msg.substring(0, 200) : msg;
    }
}
