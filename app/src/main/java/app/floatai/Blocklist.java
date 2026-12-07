package app.floatai;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;
import java.util.regex.Pattern;

/** Daftar blokir: paket yang tidak pernah discan/dikendalikan, dan label yang butuh persetujuan. */
final class Blocklist {
    private Blocklist() {}

    // Dicocokkan sebagai substring (huruf kecil) pada nama paket.
    static final String[] SCAN_BLOCK = {
        "systemui", "bank", "bca", "bni", "bri", "mandiri", "jenius", "jago", "seabank", "blu.", "flip",
        "dana", "ovo", "gopay", "shopeepay", "wallet", "paypal", "binance", "pluang", "bibit", "stockbit",
        "authenticator", "otp", "password", "keepass", "bitwarden", "lastpass", "dashlane", "1password", "keychain",
        "whatsapp", "telegram", "messaging", "messenger", "signal", "line.android",
        "ujian", "cbt", "safeexam", "ch.ethz.seb"
    };
    // Tambahan khusus agent (tidak boleh mengendalikan ini).
    static final String[] AGENT_EXTRA = {
        "packageinstaller", "permissioncontroller", "com.android.settings", "com.android.vending", "accessibility"
    };
    // Label tombol/kolom yang tidak diklik otomatis: minta persetujuan pengguna dulu.
    // Kata pendek (<= 4 huruf) harus berdiri sendiri; kata panjang cukup diawali kata tersebut.
    static final String[] SENSITIVE_LABEL = {
        "bayar", "pay", "payment", "pembayaran", "transfer", "beli", "buy", "hapus", "delete", "kirim", "send",
        "checkout", "order", "konfirmasi", "confirm", "otp", "password", "kata sandi", "pin", "kode", "setor",
        "tarik", "top up", "topup", "install", "instal", "izinkan", "allow", "setujui", "logout", "keluar akun",
        "unsubscribe", "berhenti langganan", "cancel subscription"
    };

    private static boolean hit(String s, String[] list) {
        for (String x : list) if (s.contains(x)) return true;
        return false;
    }

    private static boolean userExcluded(Context c, String pkg) {
        SharedPreferences p = c.getSharedPreferences("cfg", Context.MODE_PRIVATE);
        String raw = p.getString("excluded", "");
        for (String s : raw.split(",")) {
            String t = s.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty() && pkg.contains(t)) return true;
        }
        return false;
    }

    static boolean scanBlocked(Context c, CharSequence pkgSeq) {
        if (pkgSeq == null) return true;
        String pkg = pkgSeq.toString().toLowerCase(Locale.ROOT);
        return pkg.equals(c.getPackageName().toLowerCase(Locale.ROOT)) || hit(pkg, SCAN_BLOCK) || userExcluded(c, pkg);
    }

    static boolean agentBlocked(Context c, CharSequence pkgSeq) {
        if (pkgSeq == null) return true;
        if (scanBlocked(c, pkgSeq)) return true;
        return hit(pkgSeq.toString().toLowerCase(Locale.ROOT), AGENT_EXTRA);
    }

    static boolean sensitiveLabel(String label) {
        if (label == null || label.isEmpty()) return false;
        String s = label.toLowerCase(Locale.ROOT);
        for (String x : SENSITIVE_LABEL) {
            String q = Pattern.quote(x);
            String re = x.length() <= 4 ? "(^|\\W)" + q + "(\\W|$)" : "(^|\\W)" + q;
            if (Pattern.compile(re).matcher(s).find()) return true;
        }
        return false;
    }
}
