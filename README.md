# Jabrig AI

Asisten AI berbahasa Indonesia dengan **satu core JVM** yang dipakai tiga frontend:
Android, desktop (Swing), dan jembatan Telegram. Balasan dihasilkan lewat gateway
9router yang kompatibel dengan OpenAI; bila gateway mati, core otomatis memakai
balasan template deterministik sehingga aplikasi tetap menjawab.

Tidak ada token, kata sandi, atau kunci API yang disimpan di repositori ini.
Semua kredensial dibaca dari environment variable (atau, untuk Android, dari
`SharedPreferences` pengaturan di perangkat).

## Arsitektur

```
core/              Identitas, persona, soul, feedback, memori, engine balasan,
                   provider 9router + fallback, konektor Telegram/Email/WhatsApp,
                   kontrak PlatformAdapter (tanpa API Android/JVM-spesifik)
platform-jvm/      Adapter JVM: espeak/spd-say, amixer/pactl, STT via perintah, foto
desktop/           Frontend Swing + DesktopUiModel (semua fitur core)
android/           Aktivitas Android, TTS/STT, pembaca notifikasi, kamera/galeri
telegram-bridge/   Bot allowlist + loop getUpdates + perintah /status, /persona, dll.
```

Semua frontend memanggil `ai.jabrig.core.JabrigEngine` yang sama. Perilaku balasan,
mode, persona, prefix/suffix, dan feedback identik di ketiga platform.

Mode bawaan: `SAHABAT`; konteks kerja/karier/bisnis terdeteksi sebagai `MENTOR`.
Soul default: prefix `"Berikut analisis saya: "`, suffix `" — Semangat!"`, tone `0.9`,
humor `2/3`, bahasa `id`.
Persona: `WARM`, `PROFESSIONAL`, `CREATIVE`, `CALM`, `SMART`, `MARK_LVI`, `ULTRON`, `EV`.

## Matriks fitur

| Fitur | Android | Desktop | Telegram |
|---|---|---|---|
| Balasan teks (LLM + fallback) | ✅ | ✅ | ✅ |
| Deteksi mode / ganti persona | ✅ | ✅ | ✅ (`/mode`, `/persona`) |
| Suara (TTS) | ✅ TextToSpeech | ✅ espeak / spd-say | — (kirim teks) |
| Input suara (STT) | ✅ SpeechRecognizer | ✅ `JABRIG_STT_COMMAND` | — |
| Baca notifikasi / pesan | ✅ NotificationListener | ✅ lewat konektor | ✅ `getUpdates` |
| Volume / mute | ✅ | ✅ amixer / pactl | ✅ `/volume` |
| Foto + caption | ✅ kamera & galeri | ✅ path via dialog | ✅ kirim `/photo` |
| Feedback emoji | ✅ | ✅ | ✅ `/feedback` |
| Email SMTP/IMAP | ✅ | ✅ | ✅ `/email` |
| WhatsApp Cloud API | ✅ | ✅ | ✅ `/wa` |
| Kirim ke Telegram | ✅ | ✅ | ✅ balasan otomatis |
| Pengaturan LLM | UI `Pengaturan` | environment variable | environment variable |

## Build

Dibutuhkan JDK 17, Android SDK 35, dan Gradle 8.9. Wrapper disertakan, jadi cukup:

```bash
./gradlew clean \
  :core:test :platform-jvm:test :desktop:test :telegram-bridge:test \
  :android:assembleDebug :desktop:installDist :telegram-bridge:installDist
```

Bila memakai Gradle sistem yang sudah terverifikasi:

```bash
/home/nday/Unduhan/brahma_jadx/gradle-8.9/bin/gradle <tugas yang sama>
```

Hasil:

- APK: `android/build/outputs/apk/debug/android-debug.apk`
- Desktop: `desktop/build/install/desktop/bin/desktop`
- Bridge: `telegram-bridge/build/install/telegram-bridge/bin/telegram-bridge`

Artefak rilis beserta checksum ada di [`releases/README.md`](releases/README.md).

## Menjalankan

### Desktop

```bash
export JABRIG_LLM_BASE_URL=http://127.0.0.1:20130/v1
export JABRIG_LLM_API_KEY=<kunci-9router>
export JABRIG_LLM_MODEL=my9model-free
desktop/build/install/desktop/bin/desktop
```

GUI menyediakan kolom pesan, pilihan mode & persona, tombol Bicara/Dengar,
Baca Pesan, Foto, Feedback, kontrol volume, dan panel konektor.

### Telegram bridge

```bash
export JABRIG_TELEGRAM_TOKEN=<token-bot>
export JABRIG_ALLOWED_CHATS=7690370088       # comma-separated, opsional
telegram-bridge/build/install/telegram-bridge/bin/telegram-bridge
```

Perintah: `/start`, `/status`, `/mode <nama>`, `/persona <nama>`,
`/feedback <kind>`, `/reset`, `/volume <naik|turun|mute|unmute|0-100>`,
`/email <target> <teks>`, `/wa <target> <teks>`. Chat di luar `JABRIG_ALLOWED_CHATS`
diabaikan tanpa balasan. Teks biasa dan foto diteruskan ke engine.

### Android

Install APK debug:

```bash
adb install -r releases/Jabrig-AI-debug.apk
```

Buka aplikasi → `Pengaturan` untuk Base URL, API Key, dan Model. Berikan izin
microphone/kamera saat diminta, lalu aktifkan akses notifikasi lewat tombol
`Notifikasi` agar fitur baca pesan bekerja.

## Environment variable

| Variable | Dipakai | Default | Keterangan |
|---|---|---|---|
| `JABRIG_LLM_BASE_URL` | core | `http://127.0.0.1:20130/v1` | Endpoint OpenAI-compatible 9router |
| `JABRIG_LLM_API_KEY` | core | file `~/.config/opencode/9router.key` | Kunci API; jangan commit |
| `JABRIG_LLM_MODEL` | core | `my9model-free` | Nama model |
| `JABRIG_LLM_TIMEOUT_MS` | core | `4000` | Timeout request |
| `JABRIG_TELEGRAM_TOKEN` | bridge, Telegram connector | — | Token bot Telegram |
| `JABRIG_ALLOWED_CHATS` | bridge | `7690370088` | Daftar chat ID yang diizinkan, dipisah koma |
| `JABRIG_SMTP_HOST` | Email connector | — | Host SMTP |
| `JABRIG_SMTP_PORT` | Email connector | `587` | Port SMTP |
| `JABRIG_IMAP_HOST` | Email connector | — | Host IMAP |
| `JABRIG_IMAP_PORT` | Email connector | `993` | Port IMAPS |
| `JABRIG_MAIL_USER` | Email connector | — | User email |
| `JABRIG_MAIL_PASSWORD` | Email connector | — | Kata sandi email |
| `JABRIG_WA_TOKEN` | WhatsApp connector | — | Token WhatsApp Cloud API |
| `JABRIG_WA_PHONE_ID` | WhatsApp connector | — | Phone number ID |
| `JABRIG_WA_BASE_URL` | WhatsApp connector | `https://graph.facebook.com/v20.0` | Base URL Graph API |
| `JABRIG_STT_COMMAND` | platform-jvm | — | Perintah STT eksternal; keluaran TEKS diteruskan ke engine |
| `JABRIG_PHOTO_PATH` | platform-jvm | — | Path foto untuk caption |

Konektor yang belum dikonfigurasi tidak membuat aplikasi gagal; mereka
mengembalikan pesan `"belum dikonfigurasi"` yang jelas.

## Fallback deterministik

Bila 9router tidak dapat dijangkau atau mengembalikan error, `JabrigEngine`
menangkap `LlmException`/`RuntimeException` lalu memakai `TemplateFallbackProvider`.
Balasan tetap memakai prefix/soul, persona, dan feedback yang sama — hanya isi inti
yang berupa template. Ini juga membuat seluruh suite tes berjalan tanpa gateway.
