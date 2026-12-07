FloatAI v0.4 - basis kode FloatAI v0.2 dengan integrasi Google Gemini yang diadaptasi (belum dikompilasi/diuji di perangkat)

BUILD
Push ke GitHub -> tab Actions -> unduh artifact "floatai-debug-apk",
atau buka di Android Studio. Butuh Android 11 (API 30) ke atas.

PEMAKAIAN
1. Buka FloatAI, pilih penyedia AI (Anthropic/Claude atau Google Gemini), isi kunci API dan model penyedia tersebut, serta tujuan agent, lalu Simpan.
2. Ketuk "Uji koneksi API" untuk memastikan kunci berfungsi.
3. Aktifkan layanan aksesibilitas FloatAI.
4. Bubble "AI" - ketuk untuk menu:
   - Mulai Agent AI         : agent mengendalikan layar sesuai tujuan
   - Tanya AI tentang layar : pertanyaan bebas, jawaban berdasarkan teks layar
   - Ringkas layar (AI)     : ringkasan 3-5 poin dari teks layar
   - Scan teks / gambar area: salin teks atau OCR dari area yang dipilih
   - Mode Asisten           : pantau perubahan teks layar secara lokal
   - Log agent              : riwayat langkah agent
5. Saat agent jalan, bubble merah "■": ketuk = berhenti seketika.

KEMAMPUAN AGENT
click, long_click, type, scroll_up/down, back, home, recents, launch (buka aplikasi),
wait, done, ask_user. Aksi sensitif (bayar, kirim, hapus, izinkan, install, dll.)
selalu minta persetujuan. Jika AI berputar 4 kali dengan aksi yang sama, agent berhenti.
Jika elemen UI sedikit, tangkapan layar ikut dikirim ke penyedia AI yang dipilih (bisa dimatikan).

KEAMANAN & BATASAN
- Kunci API disimpan di SharedPreferences (teks biasa dalam penyimpanan privat aplikasi).
- Aplikasi bank, dompet, OTP, password manager, chat, dan ujian diblokir.
- Teks di layar diperlakukan sebagai data, bukan perintah (perlindungan prompt injection,
  tetapi tidak sempurna; selalu awasi agent).
- Log dan riwayat hanya di memori; hilang saat proses aplikasi berhenti.

CHANGELOG
0.4: pilihan penyedia Anthropic atau Google Gemini; kunci API dan model terpisah; persetujuan data per penyedia.
     Dibangun dengan mengadaptasi perubahan integrasi Gemini ke basis kode v0.2; perbaikan khusus v0.3 tidak termasuk.
0.2: perbaikan pencocokan kata pada daftar sensitif; minSdk 30 (screenshot butuh API 30);
     tanya/ringkas layar; launch, long_click, recents; fallback Claude Vision; log agent;
     deteksi perulangan; retry otomatis saat rate limit; uji koneksi API; persetujuan
     pengiriman data pada pertama kali agent dijalankan.
0.1: versi awal.
