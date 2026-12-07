package app.floatai;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.Locale;

/** Log aktivitas agent di memori (hilang saat proses mati). Dipakai bersama layanan dan layar pengaturan. */
final class AgentLog {
    private AgentLog() {}

    private static final int MAX = 200;
    private static final Deque<String> lines = new ArrayDeque<>();

    static synchronized void add(String s) {
        String ts = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        lines.addLast(ts + "  " + s);
        while (lines.size() > MAX) lines.removeFirst();
    }

    static synchronized String dump() {
        StringBuilder sb = new StringBuilder();
        for (String s : lines) sb.append(s).append('\n');
        return sb.length() == 0 ? "(belum ada aktivitas)" : sb.toString();
    }

    static synchronized void clear() { lines.clear(); }
}
