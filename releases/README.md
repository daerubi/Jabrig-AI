# Rilis Jabrig AI

Artefak yang diverifikasi dari commit `HEAD` dengan JDK 17 + Gradle 8.9.
Semua checksum SHA-256 dihitung dengan `sha256sum`.

| Artefak | Keterangan | SHA-256 |
|---|---|---|
| `Jabrig-AI-debug.apk` | APK Android, `package=ai.jabrig.android`, minSdk 26, targetSdk 35 | `4a729ae6faf7db2db221241f058ad6089ffcabe41916157c27359b4e86ba81f2` |
| `Jabrig-AI-desktop.tar.gz` | Distribusi desktop (wrapper: `desktop/bin/desktop`) | `935f51d887936c9fcf7f0093c3c14f197b5822161a19f1c19972e05ccf2c4320` |
| `Jabrig-AI-telegram-bridge.tar.gz` | Distribusi bridge (wrapper: `telegram-bridge/bin/telegram-bridge`) | `cd00acb4667a9acab58322eca53b8322b971a35498bdf16a1e3ae22cbe8a8dba` |

## Verifikasi ulang

```bash
cd /home/nday/workspace/Jabrig-AI
./gradlew clean \
  :core:test :platform-jvm:test :desktop:test :telegram-bridge:test \
  :android:assembleDebug :desktop:installDist :telegram-bridge:installDist

cp android/build/outputs/apk/debug/android-debug.apk releases/Jabrig-AI-debug.apk
tar -czf releases/Jabrig-AI-desktop.tar.gz -C desktop/build/install desktop
tar -czf releases/Jabrig-AI-telegram-bridge.tar.gz -C telegram-bridge/build/install telegram-bridge
sha256sum releases/Jabrig-AI-debug.apk releases/Jabrig-AI-desktop.tar.gz \
  releases/Jabrig-AI-telegram-bridge.tar.gz
```

Suite lengkap: 28 tes (core 16, platform-jvm 3, desktop 4, telegram-bridge 5),
`failures=0`, `errors=0`.

## Instal

```bash
adb install -r Jabrig-AI-debug.apk
tar -xzf Jabrig-AI-desktop.tar.gz && ./desktop/bin/desktop
tar -xzf Jabrig-AI-telegram-bridge.tar.gz && ./telegram-bridge/bin/telegram-bridge
```

Lihat [`../README.md`](../README.md) untuk environment variable dan perintah bot.
