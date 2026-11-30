# Jabrig AI — Port ke Android, Desktop, dan Telegram

Tanggal: 2026-11-27 (diperbarui 2026-11-30)
Status: menunggu persetujuan final

## Intent dan why

Tugas berasal dari sesi Hermes tanggal 2026-11-27: gabungkan fitur Brahma AI
(`BrahmaAI-Mobile-v1.0.1-release.apk`) dan Dola AI Assistant menjadi satu
asisten bernama **Jabrig AI**. Perintah lanjutannya: tambahkan persona/soul,
feedback realtime, sopan diselingi canda seperti Dola, pembacaan pesan,
konektor WhatsApp/Telegram/Email, kontrol volume, foto, hemat RAM, Bahasa
Indonesia sebagai default, ganti semua nama "BrahmaAI" menjadi "Jabrig AI",
serta adaptasi perilaku dari Mark LVI, Ultron, dan EV.

Hermes menghasilkan spesifikasi (8 dokumen di `~/Unduhan/`) dan 5 kelas Java
konfigurasi, tetapi build APK-nya gagal karena pohon dekompilasi `brahma_jadx`
rusak. Permintaan sekarang: port ulang menjadi APK Android yang benar-benar
buildable, versi desktop di PC, koneksi Telegram, lalu commit + push ke GitHub
dan tampilkan URL repo.

## Goals

- Satu **Jabrig Core** berisi seluruh logika: mode identitas, persona/soul,
  feedback, memori ringan, penyedia LLM + fallback, dan antarmuka connector.
- Tiga konsumen core yang memakai logika identik:
  1. aplikasi Android → APK yang bisa di-install;
  2. aplikasi desktop JVM (Swing) yang bisa dijalankan di PC;
  3. bridge Telegram yang menerima perintah dari chat dan membalas lewat core.
- **Semua fitur fungsional di ketiga platform**: teks + LLM, suara (TTS/STT),
  pembacaan pesan, kontrol volume, foto + caption, konektor Telegram/Email/
  WhatsApp, mode/persona, feedback realtime.
- Telegram terkoneksi ke core dengan allowlist chat ID, bukan bot terbuka.
- Repo GitHub berisi sumber + README + artefak build, sudah di-commit dan
  di-push. URL repo dilaporkan di akhir.

## Non-goals

- Tidak berusaha identik byte-for-byte dengan APK BrahmaAI lama.
- Tidak mengubah konfigurasi OpenCode, Hermes, atau layanan yang sedang jalan.
- Tidak menyimpan token Telegram, kunci email, atau token WhatsApp di repo.
- Tidak mengerjakan AI Search, browser extension, image generation, atau Pro
  mode yang ditandai *pending* di `BRAHMAAI-JABRIG_FEATURES_V2.md`.

## Anti-goals

- APK yang hanya kerangka tanpa perilaku Jabrig.
- Desktop yang cuma pembungkus web, atau connector yang cuma nama tanpa aksi.
- Repo dengan credential/key di dalam history.

## Constraints

- Java 17, Android SDK 35 + build-tools 35, Gradle 8.9 sudah tersedia.
- Flutter/Dart/Rust tidak terpasang; Kotlin/Java + Gradle satu-satunya jalur
  realistis tanpa mengunduh toolchain baru.
- `gh` terautentikasi sebagai `daerubi` dengan scope `repo`, `workflow`.
- Kunci 9router ada di `~/.config/opencode/9router.key`, tapi kedua endpoint
  (`127.0.0.1:20128` dan `:20130`) sedang **mati**. Fallback template wajib,
  dan gateway perlu dinyalakan untuk uji balasan LLM sungguhan.
- Desktop Linux punya `espeak`, `spd-say`, `amixer`, `dbus-monitor`; tidak ada
  `pactl`/`whisper`. Android memakai API OS-native.
- Token bot Telegram dan chat ID `7690370088` tersedia di konfigurasi
  OpenCode yang sudah ada; dipakai ulang lewat environment variable.

## Keputusan user (2026-11-30)

1. **Mesin balasan**: LLM lewat gateway 9router yang kompatibel OpenAI;
   kunci/model dari environment; kalau gateway gagal → template deterministik.
2. **Cakupan**: semua fitur fungsional di semua platform, termasuk Email
   SMTP/IMAP dan adapter WhatsApp aktif di desktop/Telegram.
3. **Mark LVI, Ultron, EV**: tiga preset persona tambahan, bisa dipilih lewat
   `/persona` dan UI di ketiga frontend.

## Approaches

| Jalur | Kebaikan | Keburukan |
|---|---|---|
| Patch APK lama | Paling mirip aplikasi awal | Pohon dekompilasi rusak, rapuh, desktop cuma wrapper |
| Flutter | Satu codebase Android+desktop | SDK belum ada, unduhan besar, paling lama |
| **Clean rebuild JVM** (dipilih) | Satu core, tiga frontend nyata, buildable dengan toolchain yang ada | Bukan byte-identik dengan APK lama |

## Design

### Modul core (`core/`, Java 17, tanpa dependency Android)

- `JabrigEngine` — pipeline: input → deteksi mode → persona/soul →
  `LlmProvider` → feedback → output. Fallback otomatis ke template saat
  provider gagal atau timeout.
- `IdentityMode` — `SAHABAT`, `MENTOR`, `TUTOR`, `DEBAT`, `FIKSI` + aturan
  auto-detect berdasarkan kata kunci Bahasa Indonesia.
- `PersonaProfile` — delapan preset: `WARM`, `PROFESSIONAL`, `CREATIVE`,
  `CALM`, `SMART`, `MARK_LVI`, `ULTRON`, `EV`, masing-masing punya tone
  0.1–1.0, emoji, prefix/suffix, dan aturan gaya bicara.
- `SoulConfiguration` — gaya pesan, humor 0–3, empati, emoji, bahasa default
  Indonesia.
- `FeedbackSystem` — mode `IMMEDIATE`/`THOUGHTS`/`ON_DEMAND`/`DISABLED`,
  quick feedback (👍 👎 😐 ⚡ 🌸 😂 💼), penyesuaian adaptif.
- `MemoryCache` — LRU 500 entri, TTL 1 jam.
- `LlmProvider` + `NineRouterProvider` + `TemplateFallbackProvider` —
  `java.net.http.HttpClient` ke `${JABRIG_LLM_BASE_URL}` (default
  `http://127.0.0.1:20130/v1`), key dari `${JABRIG_LLM_API_KEY}` atau file
  `~/.config/opencode/9router.key`, model `${JABRIG_LLM_MODEL}` (default
  `my9model-free`), timeout pendek + retry satu kali.
- `Connector` + implementasi: `TelegramConnector`, `EmailConnector`
  (JavaMail SMTP/IMAP), `WhatsAppConnector` (WhatsApp Cloud API HTTP dengan
  token/phone ID dari environment, atau bridge lokal yang dikonfigurasi).
- `MessageReadingService`, `VoiceController`, `PhotoCaptionService` —
  kontrak + implementasi yang memanggil adapter platform.

### Adapter platform

| Fitur | Android | Desktop (Linux) | Telegram bridge |
|---|---|---|---|
| Teks + LLM | UI native → engine | Swing → engine | pesan → engine → `sendMessage` |
| TTS | `TextToSpeech` | `espeak`/`spd-say` via process | kirim teks + suara bila didukung API |
| STT | `SpeechRecognizer` | CLI STT opsional lewat config; default input teks | voice note → transkrip via provider/config |
| Baca pesan | `NotificationListenerService` | `dbus-monitor` + inbox connector | pesan masuk connector dibacakan/dilaporkan |
| Volume | `AudioManager` | `amixer` | perintah `/volume` → desktop/Android via bridge |
| Foto + caption | camera/gallery intent → engine | file picker → engine | kirim gambar → caption via engine |
| Email | JavaMail | JavaMail | `/email` → JavaMail |
| WhatsApp | Cloud API HTTP | Cloud API HTTP | `/wa` → Cloud API HTTP |

Kredensial Email/WhatsApp/Telegram dibaca dari environment dan tidak pernah
ditulis ke repo. Bila kredensial tidak ada, adapter melaporkan *not configured*
secara eksplisit, bukan diam-diam gagal.

### Frontend

- `android/` — Gradle + AGP 8.5.0, namespace `ai.jabrig.android`, minSdk 26,
  targetSdk 35, UI Android View native. Izin: INTERNET, CAMERA, RECORD_AUDIO,
  BIND_NOTIFICATION_LISTENER_SERVICE, READ/WRITE EXTERNAL STORAGE sesuai
  kebutuhan.
- `desktop/` — Swing: kolom input, area output, pemilih mode & persona, tombol
  feedback, tombol suara/foto, panel konektor.
- `telegram-bridge/` — `java.net.http.HttpClient` long polling `getUpdates`,
  allowlist `JABRIG_ALLOWED_CHATS`, token `JABRIG_TELEGRAM_TOKEN`. Perintah:
  `/start`, `/mode`, `/persona`, `/feedback`, `/status`, `/reset`, `/volume`,
  `/email`, `/wa`.

### Keputusan builder (bukan keputusan user)

- Mode default **Sahabat** hangat humor 2/3; konteks kerja/target/bisnis/
  karier otomatis beralih ke **Mentor** dengan format "langkah praktis →
  pro/kontra → pertanyaan pemicu" dari `DIRECTOR_DEFAULT_SOUL.md`.
- Prefix/suffix default memakai finalisasi Hermes: `"Berikut analisis saya: "`
  dan `" — Semangat!"`, tone 0.9.
- Karena tidak ada spek lokal untuk tiga persona baru: `MARK_LVI` = tegas,
  teknis, analitis; `ULTRON` = strategis, efisien, dingin, sedikit sinis;
  `EV` = energik, santai, humoris. Ini dapat dikoreksi setelah implementasi.
- Nama repo: `daerubi/Jabrig-AI`, public.

### Build dan verifikasi

- `./gradlew :core:test` — unit test deteksi mode, delapan persona, format
  soul, feedback, LRU, fallback LLM.
- `./gradlew :android:assembleDebug` →
  `android/build/outputs/apk/debug/android-debug.apk`.
- `./gradlew :desktop:installDist` dan `./gradlew :telegram-bridge:installDist`.
- Uji nyata Telegram: kirim `/status` dari chat `7690370088` dan lihat balasan.
- Uji nyata LLM: nyalakan gateway 9router, kirim pesan, verifikasi balasan
  bukan template; matikan gateway, verifikasi fallback tetap balas.
- Email/WhatsApp diverifikasi dengan kredensial bila Mau berikan; tanpa itu
  hanya status *not configured* yang diuji.

## Yang tersisa untuk builder

- Struktur paket Java dan daftar file sumber tepat.
- Detail UI Android/Swing dan resource string.
- Versi dependency Gradle/AGP final yang bisa resolve di mesin ini.
- Implementasi adapter Email/WhatsApp sesuai batas kredensial di atas.
