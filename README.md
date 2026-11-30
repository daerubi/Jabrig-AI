# Jabrig AI

Asisten AI satu core untuk Android, desktop, dan Telegram. Balasan Bahasa Indonesia
lewat gateway 9router dengan fallback template ketika gateway mati.

Status: implementasi berjalan. Lihat `docs/superpowers/specs/` dan `docs/superpowers/plans/`.

## Build

```bash
./gradlew :core:test :platform-jvm:test :desktop:test :telegram-bridge:test
./gradlew :android:assembleDebug :desktop:installDist :telegram-bridge:installDist
```

Dokumentasi lengkap, daftar environment variable, dan artefak menyusul.
