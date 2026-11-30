# Jabrig AI Port Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build one JVM `Jabrig Core` and ship it through three real frontends (Android APK, Linux desktop, Telegram bridge), then push the repo to GitHub.

**Architecture:** `core/` holds all behavior with zero Android/platform imports; `android/`, `platform-jvm/`, `desktop/`, `telegram-bridge/` consume it through `PlatformAdapter` and `Connector` interfaces. Replies come from `NineRouterProvider` (OpenAI-compatible) with `TemplateFallbackProvider` behind it, so a dead gateway never produces silence.

**Tech Stack:** Java 17, Gradle 8.9 (`/home/nday/Unduhan/brahma_jadx/gradle-8.9/bin/gradle`), AGP 8.5.0, Android SDK 35 (`/home/nday/android-sdk`), JUnit Jupiter 5.10.2, Gson 2.11.0, Jakarta Mail 2.0.1, Java `HttpClient`, Swing.

**Spec:** `docs/superpowers/specs/2026-11-27-jabrig-ai-port-design.md`

## Global Constraints

- Java 17 source/target in every JVM module; Android `compileSdk 35`, `minSdk 26`, namespace `ai.jabrig.android`, applicationId `ai.jabrig.android`.
- Gradle 8.9; AGP 8.5.0; `sdk.dir=/home/nday/android-sdk` lives in untracked `local.properties`.
- All user-facing copy in Bahasa Indonesia by default. Rename every `BrahmaAI` occurrence to `Jabrig AI`.
- Default identity `SAHABAT`, humor `2` (skala 0–3), empathy on, emoji on, informal `aku-kamu`.
- Default soul prefix exactly `"Berikut analisis saya: "`, suffix exactly `" — Semangat!"`, tone `0.9`.
- Auto-switch to `MENTOR` when message mentions pekerjaan/target/bisnis/karier. Mentor format: langkah praktis → pro/kontra → satu pertanyaan pemicu.
- Eight personas exactly: `WARM`, `PROFESSIONAL`, `CREATIVE`, `CALM`, `SMART`, `MARK_LVI`, `ULTRON`, `EV`.
- Credentials only from environment; never commit token, API key, SMTP password, or `local.properties`.
- RAM-light: no Compose, no reflection-heavy frameworks, core has no transitive Android dependency.

## Review Focus

1. Empty/blank input → never call the LLM, return a short Indonesian prompt. Test: Task 2 `emptyMessageDoesNotCallProvider`.
2. Gateway down, bad key, or timeout → reply still produced by template fallback, no exception escapes `respond`. Test: Task 3 `throwingProviderFallsBackToTemplate`.
3. Connector without credentials → explicit "belum dikonfigurasi" status, not silent failure. Test: Task 4 `unconfiguredConnectorsReportExplicitly`.
4. Volume out of range and unknown action → clamp to 0..1 and return readable error, arguments passed as list (no shell injection). Test: Task 5 `volumeClampsAndRejectsUnknownAction`.
5. Telegram chat outside allowlist → ignored, no reply sent. Test: Task 8 `disallowedChatGetsNoReply`.

---

## File Structure

```
Jabrig-AI/
├── settings.gradle                       modules: core, platform-jvm, android, desktop, telegram-bridge
├── build.gradle                          root plugins + java toolchain 17
├── gradle.properties                     JVM.args for low memory
├── .gitignore                            local.properties, build/, *.apk? (APK kept under releases/)
├── README.md                             install + run + env vars + feature matrix
├── core/
│   ├── build.gradle                      java-library, Gson, Jakarta Mail, JUnit 5
│   └── src/{main,test}/java/ai/jabrig/core/
│       ├── JabrigEngine.java
│       ├── identity/{IdentityMode,IdentityDetector}.java
│       ├── persona/{PersonaProfile,PersonaRegistry}.java
│       ├── soul/SoulConfiguration.java
│       ├── feedback/{FeedbackMode,FeedbackKind,FeedbackSystem}.java
│       ├── memory/MemoryCache.java
│       ├── llm/{LlmProvider,LlmException,NineRouterProvider,TemplateFallbackProvider}.java
│       ├── connector/{Connector,ConnectorResult,TelegramConnector,EmailConnector,WhatsAppConnector}.java
│       ├── platform/{PlatformAdapter,NoopPlatformAdapter}.java
│       └── service/{MessageReadingService,VoiceController,PhotoCaptionService}.java
├── platform-jvm/
│   ├── build.gradle                      depends core
│   └── src/{main,test}/java/ai/jabrig/platform/JvmPlatformAdapter.java
├── desktop/
│   ├── build.gradle                      application plugin, depends core + platform-jvm
│   └── src/{main,test}/java/ai/jabrig/desktop/{DesktopApp,DesktopUiModel}.java
├── android/
│   ├── build.gradle                      com.android.application, depends core
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/ai/jabrig/android/
│       │   ├── MainActivity.java
│       │   ├── SettingsActivity.java
│       │   ├── AndroidPlatformAdapter.java
│       │   └── JabrigNotificationListener.java
│       └── res/values/{strings.xml,themes.xml}
├── telegram-bridge/
│   ├── build.gradle                      application plugin, depends core + platform-jvm
│   └── src/{main,test}/java/ai/jabrig/telegram/{TelegramApi,Update,BridgeCommandHandler,TelegramBridge}.java
└── releases/                             built APK + distributions (committed)
```

---

### Task 1: Gradle skeleton and repository hygiene

**Files:**
- Create: `settings.gradle`, `build.gradle`, `gradle.properties`, `.gitignore`, `local.properties` (untracked), `README.md`
- Create: `core/build.gradle`, `platform-jvm/build.gradle`, `desktop/build.gradle`, `android/build.gradle`, `telegram-bridge/build.gradle`
- Test: `docs/superpowers/plans/...` none — verification is a Gradle task run

**Interfaces:**
- Produces: module paths `:core`, `:platform-jvm`, `:desktop`, `:android`, `:telegram-bridge`; `:core:test` available; `:desktop:installDist` and `:telegram-bridge:installDist` available.

- [ ] **Step 1: Write root build files**

`settings.gradle`: `rootProject.name = 'JabrigAI'` and the five `include(...)` lines. Root `build.gradle`: no root Java plugin; only a `clean` convenience task. `gradle.properties`: `org.gradle.jvmargs=-Xmx1024m -Dfile.encoding=UTF-8`. `.gitignore`: `local.properties`, `.gradle/`, `**/build/`, `**/.cxx/`, `*.iml`. `local.properties`: `sdk.dir=/home/nday/android-sdk`.

- [ ] **Step 2: Write module build files**

`:core`: `java-library`, `sourceCompatibility=17`, deps `com.google.code.gson:gson:2.11.0`, `com.sun.mail:jakarta.mail:2.0.1`, `testImplementation org.junit.jupiter:junit-jupiter:5.10.2`, `test { useJUnitPlatform() }`.
`:platform-jvm`: `java-library`, Java 17, `implementation project(':core')`, same JUnit test setup.
`:desktop`: `application` plugin, `mainClass = ai.jabrig.desktop.DesktopApp`, `implementation project(':core')`, `implementation project(':platform-jvm')`, JUnit test setup.
`:android`: `com.android.application` version `8.5.0`, `compileSdk 35`, `minSdk 26`, `namespace`/`applicationId` `ai.jabrig.android`, `javaCompatibility VERSION_17`, `implementation project(':core')`.
`:telegram-bridge`: `application` plugin, `mainClass = ai.jabrig.telegram.TelegramBridge`, deps core + platform-jvm + JUnit.
Use `google()` then `mavenCentral()` in every `repositories` block (root `allprojects` is acceptable).

- [ ] **Step 3: Verify Gradle resolves the project**

Run: `/home/nday/Unduhan/brahma_jadx/gradle-8.9/bin/gradle -p /home/nday/workspace/Jabrig-AI projects --offline`
Expected: `Root project 'JabrigAI'` with all five subprojects listed. If AGP 8.5.0 is missing offline, rerun once without `--offline` (network to `dl.google.com` verified).

- [ ] **Step 4: Generate and commit wrapper**

Run: `/home/nday/Unduhan/brahma_jadx/gradle-8.9/bin/gradle -p /home/nday/workspace/Jabrig-AI wrapper --gradle-version 8.9 --distribution-type bin`

- [ ] **Step 5: Commit**

```bash
git -C /home/nday/workspace/Jabrig-AI init
git -C /home/nday/workspace/Jabrig-AI add settings.gradle build.gradle gradle.properties .gitignore gradlew gradlew.bat gradle/wrapper README.md core/build.gradle platform-jvm/build.gradle desktop/build.gradle android/build.gradle telegram-bridge/build.gradle
git -C /home/nday/workspace/Jabrig-AI commit -m "build: gradle multi-module skeleton for Jabrig AI"
```

---

### Task 2: Core identity, persona, soul, feedback, memory, engine

**Files:**
- Create: `core/src/main/java/ai/jabrig/core/identity/IdentityMode.java`, `IdentityDetector.java`
- Create: `core/src/main/java/ai/jabrig/core/persona/PersonaProfile.java`, `PersonaRegistry.java`
- Create: `core/src/main/java/ai/jabrig/core/soul/SoulConfiguration.java`
- Create: `core/src/main/java/ai/jabrig/core/feedback/FeedbackMode.java`, `FeedbackKind.java`, `FeedbackSystem.java`
- Create: `core/src/main/java/ai/jabrig/core/memory/MemoryCache.java`
- Create: `core/src/main/java/ai/jabrig/core/JabrigEngine.java`
- Test: `core/src/test/java/ai/jabrig/core/CoreBehaviourTest.java`

**Interfaces:**
- Consumes: `LlmProvider.complete(String systemPrompt, String userMessage)` from Task 3; for this task tests use a lambda/inline stub provider.
- Produces:
  - `IdentityMode.detect` via `IdentityDetector.detect(String) -> IdentityMode` (default `SAHABAT`).
  - `PersonaProfile` enum constants with `label`, `emoji`, `tone` (double), and `String styleInstruction()`.
  - `PersonaRegistry.byName(String) -> PersonaProfile` (case-insensitive, aliases `marklvi`, `lvi`, `warm`, `hangat`), `all() -> List<PersonaProfile>`.
  - `SoulConfiguration` with `get/setMessageStyle`, `get/setHumor` (0..3), `get/setFormalTone`, `get/setUseEmoji`, `get/setEmpathy`, `get/setInformalPronouns`, `get/setLanguage`, `get/setPrefix`, `get/setSuffix`, `get/setTone`; defaults `SANTAI`, `2`, `false`, `true`, `true`, `true`, `"id"`, `"Berikut analisis saya: "`, `" — Semangat!"`, `0.9`.
  - `FeedbackKind` constants `THUMBS_UP, THUMBS_DOWN, NEUTRAL, ENERGY, FLOW, LAUGH, BUSINESS` with emoji `👍 👎 😐 ⚡ 🌸 😂 💼`.
  - `FeedbackSystem.record(FeedbackKind)`, `mode()`, `hint()`, `adjustment()` (double in -0.2..0.2), `setMode(FeedbackMode)`.
  - `MemoryCache(int maxEntries, Duration ttl)`, `put(String,String)`, `get(String) -> Optional<String>`, `size()`, `clear()`.
  - `JabrigEngine(LlmProvider provider, SoulConfiguration soul, FeedbackSystem feedback, MemoryCache memory)`, `respond(String)`, `respond(String, IdentityMode, PersonaProfile)`, `setPersona(PersonaProfile)`, `persona()`, `soul()`, `feedback()`, `memory()`.

- [ ] **Step 1: Write the failing tests**

`CoreBehaviourTest.java` with JUnit 5 tests and assertions:
- `emptyMessageDoesNotCallProvider`: a provider that throws if called; `engine.respond("  ")` returns a non-blank Indonesian string containing `"Ada yang bisa saya bantu"`; call counter stays 0.
- `detectsMentorForWorkContext`: `IdentityDetector.detect("target karier dan bisnis saya")` == `MENTOR`; `detect("lagi sedih")` == `SAHABAT`.
- `personaRegistryResolvesNewPresets`: `byName("MARK_LVI")`, `byName("ultron")`, `byName("EV")` return the exact constants; `byName("tidak-ada")` returns `WARM`; `all()` has size 8.
- `soulDefaultsArePinned`: default prefix/suffix/tone/humor/language exactly as in Global Constraints; `setHumor(9)` throws `IllegalArgumentException`.
- `feedbackAdjustmentStaysBounded`: 100× `THUMBS_UP` then `adjustment() <= 0.2`; `hint()` contains all seven emoji.
- `memoryCacheIsLruAndExpires`: `new MemoryCache(2, Duration.ofMillis(50))`, put a/b, get a, put c → `get("b")` empty; after 80ms `get("a")` and `get("c")` empty.
- `enginesWrapsPrefixSuffixAndPersona`: stub provider returns `"INTI"`; `engine.respond("halo", SAHABAT, WARM)` starts with `"Berikut analisis saya: "`, contains `"INTI"`, ends with `" — Semangat!"`, and contains the WARM emoji.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :core:test`
Expected: compile failure — `LlmProvider`, `JabrigEngine` and the other classes do not exist yet.

- [ ] **Step 3: Implement identity, persona, soul, feedback, memory**

`IdentityDetector`: lowercase + `contains` keyword sets — Sahabat `{curhat, sedih, masalah pribadi, galau, kesedihan}`, Mentor `{pekerjaan, target, bisnis, karier, kerja, deadline}`, Tutor `{belajar, latihan, pelajaran, bahasa}`, Debat `{opini, debat, argumen, analisis, ide}`, Fiksi `{cerita, imajinasi, roleplay, fiksi}`; first match in that order wins, else `SAHABAT`.
`PersonaProfile.styleInstruction()` exact strings:
- WARM: `"Hangat, ramah, santai, dan tidak menghakimi."`
- PROFESSIONAL: `"Jelas, profesional, ramah, dan efisien."`
- CREATIVE: `"Seru, kreatif, bermain, dan humoris."`
- CALM: `"Tenang, menenangkan, dan damai."`
- SMART: `"Cerdas, akurat, langsung, dan berbasis fakta."`
- MARK_LVI: `"Tegas, teknis, dan analitis. Bedah sistem langkah demi langkah."`
- ULTRON: `"Strategis, efisien, dingin, sedikit sinis. Fokus pada rencana dan hasil."`
- EV: `"Energik, santai, humoris, dan penuh semangat."`
`FeedbackSystem.adjustment()`: `+0.05` per positive kind (`THUMBS_UP, ENERGY, FLOW, LAUGH, BUSINESS`), `-0.05` per `THUMBS_DOWN`, `NEUTRAL` no change, clamped to `[-0.2, 0.2]`.
`MemoryCache`: `LinkedHashMap`(accessOrder=true), evict eldest on `put` past capacity, skip expired on `get` and remove them.

- [ ] **Step 4: Implement `JabrigEngine`**

`respond(String)` calls `respond(message, IdentityDetector.detect(message), persona())`. Blank message returns `"Ada yang bisa saya bantu hari ini?"` without touching the provider. Build the system prompt by joining: mode instruction (Mentor → the exact three-step format from the spec), `persona.styleInstruction()`, `"Humor: " + humor + "/3"`, `"Bahasa: Indonesia"`, emoji/empathy/informal-pronoun flags. Wrap provider output with `soul.prefix + output + soul.suffix`; append `feedback.hint()` when mode is `IMMEDIATE`; store `message → result` in memory. Catch `LlmException | RuntimeException` from the provider and route to `TemplateFallbackProvider` (wired in Task 3) so tests never see an exception.

- [ ] **Step 5: Run tests to verify they pass**

Run: `./gradlew :core:test`
Expected: `BUILD SUCCESSFUL`, all seven tests pass.

- [ ] **Step 6: Commit**

```bash
git -C /home/nday/workspace/Jabrig-AI add core/src
git -C /home/nday/workspace/Jabrig-AI commit -m "feat(core): identity, personas, soul, feedback, memory and engine"
```

---

### Task 3: LLM provider and deterministic fallback

**Files:**
- Create: `core/src/main/java/ai/jabrig/core/llm/LlmProvider.java`, `LlmException.java`, `NineRouterProvider.java`, `TemplateFallbackProvider.java`
- Modify: `core/src/main/java/ai/jabrig/core/JabrigEngine.java`
- Test: `core/src/test/java/ai/jabrig/core/LlmTest.java`

**Interfaces:**
- Consumes: `Gson` 2.11.0 (`Gson`, `JsonObject`, `JsonParser`).
- Produces:
  - `interface LlmProvider { String complete(String systemPrompt, String userMessage) throws LlmException; }`
  - `NineRouterProvider(String baseUrl, String apiKey, String model, Duration timeout)`, `static NineRouterProvider fromEnvironment()`, `name()`.
  - `TemplateFallbackProvider()` implements `LlmProvider`.
  - `LlmException extends Exception` with `(String message, Throwable cause)`.

- [ ] **Step 1: Write the failing tests, using `com.sun.net.httpserver.HttpServer` on port 0**

- `nineRouterParsesChatCompletion`: local handler asserts `Authorization: Bearer test-key`, reads JSON body, asserts `model` == `my9model-free` and two messages with roles `system`/`user`, responds `{"choices":[{"message":{"content":"balasan dari server"}}]}`. Assert `complete(...)` returns `"balasan dari server"`.
- `throwingProviderFallsBackToTemplate`: provider throws `new LlmException("down", null)`; `engine.respond("halo")` returns a non-blank Indonesian reply containing `"halo"` or a generic help phrase; no exception.
- `fallbackIsDeterministic`: two calls to `TemplateFallbackProvider.complete(system, "halo")` return identical strings.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :core:test --tests ai.jabrig.core.LlmTest`
Expected: compile failure — LLM classes absent.

- [ ] **Step 3: Implement `LlmProvider`, `LlmException`, `TemplateFallbackProvider`**

`TemplateFallbackProvider` builds a deterministic Indonesian answer from the user text: `"Saya menangani pesanmu: \"" + truncatedUser + "\". " + personaOrModeHintFromSystem + " Nomor ini balasan template karena layanan AI tidak tersedia."` Truncate user text to 120 chars. No randomness, no timestamp.

- [ ] **Step 4: Implement `NineRouterProvider`**

`fromEnvironment()`: `JABRIG_LLM_BASE_URL` default `"http://127.0.0.1:20130/v1"`, `JABRIG_LLM_API_KEY` else first line of `~/.config/opencode/9router.key` trimmed, `JABRIG_LLM_MODEL` default `"my9model-free"`, `JABRIG_LLM_TIMEOUT_MS` default `4000`. `complete()` POSTs to `baseUrl + "/chat/completions"` with `Content-Type: application/json`, `Authorization: Bearer <key>`, body `{"model":..., "messages":[{"role":"system","content":...},{"role":"user","content":...}], "temperature":0.9}`. Parse `choices[0].message.content`; on non-2xx, malformed JSON, or timeout wrap in `LlmException`. Retry once on timeout/5xx only.

- [ ] **Step 5: Wire fallback into `JabrigEngine`**

In the provider-catch block of `respond(...)`, call `new TemplateFallbackProvider().complete(systemPrompt, userMessage)` and continue the normal prefix/suffix/hint wrapping. Every provider failure produces a substantive template reply; no `"Maaf, koneksi..."` placeholder.

- [ ] **Step 6: Run tests to verify they pass**

Run: `./gradlew :core:test`
Expected: `BUILD SUCCESSFUL`, `LlmTest` and all Task 2 tests pass.

- [ ] **Step 7: Commit**

```bash
git -C /home/nday/workspace/Jabrig-AI add core/src
git -C /home/nday/workspace/Jabrig-AI commit -m "feat(core): 9router LLM provider with deterministic fallback"
```

---

### Task 4: Connectors and platform contracts

**Files:**
- Create: `core/src/main/java/ai/jabrig/core/connector/{Connector,ConnectorResult,TelegramConnector,EmailConnector,WhatsAppConnector}.java`
- Create: `core/src/main/java/ai/jabrig/core/platform/{PlatformAdapter,NoopPlatformAdapter}.java`
- Create: `core/src/main/java/ai/jabrig/core/service/{MessageReadingService,VoiceController,PhotoCaptionService}.java`
- Test: `core/src/test/java/ai/jabrig/core/ConnectorTest.java`

**Interfaces:**
- Consumes: Jakarta Mail 2.0.1, JDK `HttpClient`, `JabrigEngine` from Task 2.
- Produces:
  - `record ConnectorResult(boolean ok, String message)`
  - `interface Connector { String id(); boolean isConfigured(); ConnectorResult send(String target, String text, List<String> photoPaths); ConnectorResult receive(); }`
  - `TelegramConnector(String token, String baseUrl)`, `TelegramConnector.fromEnvironment()`, `String allowedChats()`.
  - `EmailConnector(String smtpHost,int smtpPort,String imapHost,int imapPort,String user,String password)`, `fromEnvironment()`.
  - `WhatsAppConnector(String token,String phoneId,String baseUrl)`, `fromEnvironment()`.
  - `interface PlatformAdapter { void speak(String text); String listen(); String readLatestMessage(); void setVolume(double level01); void adjustVolume(double delta01); void mute(); void unmute(); String pickPhoto(); String captionPhoto(String path, String caption); }`
  - `NoopPlatformAdapter` — all methods no-op or return `""`.
  - `MessageReadingService(PlatformAdapter adapter, List<Connector> connectors)` with `String readAndSpeak()`.
  - `VoiceController(PlatformAdapter adapter, JabrigEngine engine)` with `String voiceRoundTrip()`.
  - `PhotoCaptionService(PlatformAdapter adapter, JabrigEngine engine)` with `String caption(String path, String prompt)`.

- [ ] **Step 1: Write the failing tests**

- `unconfiguredConnectorsReportExplicitly`: `new TelegramConnector("", "https://api.telegram.org").send("1","halo",List.of())` → `ok=false`, message contains `"belum dikonfigurasi"`; same for `EmailConnector.fromEnvironment()` when the six env vars are absent and `WhatsAppConnector.fromEnvironment()`.
- `telegramSendAndReceiveAgainstLocalServer`: `HttpServer` handler for `/botTEST/sendMessage` returns `{"ok":true,"result":{}}` and for `/botTEST/getUpdates` returns `{"ok":true,"result":[]}`; assert both `ConnectorResult.ok` are true.
- `noopAdapterIsSafe`: instantiate `NoopPlatformAdapter`, call every method, assert no exception and string methods return `""`.
- `messageReadingServiceSkipsUnconfiguredConnectors`: service with one unconfigured TelegramConnector; `readAndSpeak()` returns a string containing `"belum dikonfigurasi"` and does not throw.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :core:test --tests ai.jabrig.core.ConnectorTest`
Expected: compile failure — connector/platform classes absent.

- [ ] **Step 3: Implement connectors**

`ConnectorResult` is a record. Each connector's `isConfigured()` checks its required env fields non-blank. `send()` returns explicit `"<Platform> belum dikonfigurasi"` when `!isConfigured()`. Telegram: POST `sendMessage` with `chat_id`+`text`; when `photoPaths` non-empty POST `sendPhoto` with `photo`+`caption` for each path. `receive()` GET `getUpdates`, return count summary. Email: SMTP transport with `Session.getInstance(Properties)` and `InternetAddress`, IMAP `Folder.open(READ_ONLY)` reading newest message subject. WhatsApp: POST to `baseUrl + "/" + phoneId + "/messages"` with JSON `{"messaging_product":"whatsapp","to":target,"type":"text","text":{"body":text}}`; header `Authorization: Bearer <token>`. Encode JSON with Gson. No credentials in logs.

- [ ] **Step 4: Implement platform contracts and services**

Interfaces exactly as listed. `MessageReadingService.readAndSpeak()` loops configured connectors, collects `receive().message()`, calls `adapter.speak()` on the joined summary, returns the summary (or explicit unconfigured message when none configured). `VoiceController.voiceRoundTrip()` calls `adapter.listen()`; if blank returns `"Tidak ada suara yang terdeteksi."`; otherwise `engine.respond(text)` then `adapter.speak(response)` and returns response. `PhotoCaptionService.caption(path, prompt)` validates `path` non-blank and calls `engine.respond(prompt + " (foto: " + path + ")")`, then `adapter.captionPhoto(path, result)`.

- [ ] **Step 5: Run tests to verify they pass**

Run: `./gradlew :core:test`
Expected: `BUILD SUCCESSFUL`, all tests including Task 2/3 pass.

- [ ] **Step 6: Commit**

```bash
git -C /home/nday/workspace/Jabrig-AI add core/src
git -C /home/nday/workspace/Jabrig-AI commit -m "feat(core): telegram/email/whatsapp connectors and platform contracts"
```

---

### Task 5: JVM platform adapter

**Files:**
- Create: `platform-jvm/src/main/java/ai/jabrig/platform/JvmPlatformAdapter.java`
- Test: `platform-jvm/src/test/java/ai/jabrig/platform/JvmPlatformAdapterTest.java`

**Interfaces:**
- Consumes: `PlatformAdapter` from Task 4.
- Produces: `JvmPlatformAdapter()`; `static List<String> volumeCommand(double level01, boolean hasPactl)`, `static List<String> buildSpeakCommand(String text, boolean hasEspeak)`, `static double clamp(double level01)`.

- [ ] **Step 1: Write the failing tests**

- `volumeClampsAndRejectsUnknownAction`: `clamp(1.7)==1.0`, `clamp(-0.2)==0.0`; `volumeCommand(0.5,false)` equals `List.of("amixer","sset","Master","50%")`; `volumeCommand(0.5,true)` equals `List.of("pactl","set-sink-volume","@DEFAULT_SINK@","50%")`.
- `speakCommandUsesEspeakWhenAvailable`: `buildSpeakCommand("halo",true)` equals `List.of("espeak","-s","150","halo")`; with `false` equals `List.of("spd-say","halo")`.
- `blankTextDoesNotSpawnProcess`: `adapter.speak("  ")` returns without throwing (test uses a subclass overriding `run` counter — expose `protected int launchedProcesses` field for the assertion).

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :platform-jvm:test`
Expected: compile failure — adapter absent.

- [ ] **Step 3: Implement `JvmPlatformAdapter`**

Use `ProcessBuilder(List<String>)` only, never `sh -c`. Resolve tool availability with `Files.isExecutable(Path.of("/usr/bin/<name>"))` or `command -v` equivalent; cache the result. `speak()` skip blank text; `listen()` returns `System.getenv("JABRIG_STT_COMMAND")` result when set, else `""`. `readLatestMessage()` returns `""` (connectors own this). `setVolume`/`adjustVolume`/`mute`/`unmute` use the static command builder with `amixer -D pulse` fallback when `pactl` is absent. `pickPhoto()` returns `System.getenv("JABRIG_PHOTO_PATH")` or `""`. `captionPhoto(path, caption)` returns `"<path> — <caption>"` after writing the caption to `<path>.caption.txt` when the file exists.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :platform-jvm:test`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git -C /home/nday/workspace/Jabrig-AI add platform-jvm/src
git -C /home/nday/workspace/Jabrig-AI commit -m "feat(platform-jvm): espeak, amixer and photo adapter"
```

---

### Task 6: Desktop Swing frontend

**Files:**
- Create: `desktop/src/main/java/ai/jabrig/desktop/DesktopUiModel.java`, `DesktopApp.java`
- Test: `desktop/src/test/java/ai/jabrig/desktop/DesktopUiModelTest.java`

**Interfaces:**
- Consumes: `JabrigEngine`, `PlatformAdapter`, `Connector`, `PersonaRegistry`, `IdentityMode` from Tasks 2–4; `JvmPlatformAdapter` from Task 5.
- Produces: `DesktopUiModel(JabrigEngine engine, PlatformAdapter adapter, List<Connector> connectors)` with `String submit(String text)`, `String setModeAndSubmit(String text, String modeName)`, `String setPersonaAndSubmit(String text, String personaName)`, `void speakLast()`, `String readMessages()`, `String volume(String action)`, `String photo(String path, String caption)`, `String connector(String id, String target, String text)`, `String lastResponse()`.

- [ ] **Step 1: Write the failing tests**

- `submitUsesEngine`: stub engine returns `"OK"`; `submit("halo")` returns text containing `"OK"`.
- `setPersonaAndSubmitResolvesUltron`: call with `"ultron"`, assert `engine.persona() == PersonaProfile.ULTRON`.
- `setModeAndSubmitUnknownModeFallsBackToSahabat`: call with `"nonsense"`, assert the reply is non-blank and does not throw.
- `volumeActionsAreReadable`: with `NoopPlatformAdapter`, `volume("naik")` and `volume("mute")` return strings containing `"volume"`; `volume("bogus")` contains `"tidak dikenali"`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :desktop:test`
Expected: compile failure — UI model absent.

- [ ] **Step 3: Implement `DesktopUiModel`**

Parse mode with `IdentityMode.valueOf(modeName.toUpperCase())` in try/catch → `SAHABAT`. Parse persona with `PersonaRegistry.byName`. `volume(action)`: `naik`→`adjustVolume(0.1)`, `turun`→`adjustVolume(-0.1)`, `mute`→`mute()`, `unmute`→`unmute()`, numeric `0..100`→`setVolume(n/100.0)`, else return `"Perintah volume tidak dikenali: " + action`. `connector(id,...)` finds by `Connector.id()` and returns explicit not-found message.

- [ ] **Step 4: Implement `DesktopApp` (Swing)**

`JFrame` "Jabrig AI", `JTextArea` output (editable false), `JTextField` input, buttons `Kirim`, `Bicara`, `Baca Pesan`, `Foto`, mode `JComboBox` (SAHABAT/MENTOR/TUTOR/DEBAT/FIKSI), persona `JComboBox` (eight labels), feedback row `👍 👎 😐 ⚡ 🌸 😂 💼`, volume row `Naik/Turun/Mute/Unmute/0–100`, connector row with target+text fields. Wire every control to `DesktopUiModel`; action listeners run engine calls in a `SwingWorker` so the UI stays responsive; results appended to the output area. Build engine with `NineRouterProvider.fromEnvironment()` in `main()`.

- [ ] **Step 5: Run tests and build the distribution**

Run: `./gradlew :desktop:test :desktop:installDist`
Expected: tests pass; `desktop/build/install/desktop/bin/desktop` exists.

- [ ] **Step 6: Commit**

```bash
git -C /home/nday/workspace/Jabrig-AI add desktop/src
git -C /home/nday/workspace/Jabrig-AI commit -m "feat(desktop): Swing frontend wired to Jabrig Core"
```

---

### Task 7: Android APK

**Files:**
- Create: `android/src/main/AndroidManifest.xml`
- Create: `android/src/main/java/ai/jabrig/android/{MainActivity,SettingsActivity,AndroidPlatformAdapter,JabrigNotificationListener}.java`
- Create: `android/src/main/res/values/strings.xml`, `themes.xml`

**Interfaces:**
- Consumes: core modules from Tasks 2–4, `IdentityMode`, `PersonaRegistry`, `NineRouterProvider`.
- Produces: `AndroidPlatformAdapter(Activity activity)` implementing `PlatformAdapter`; `JabrigNotificationListener extends NotificationListenerService` with `static volatile String lastNotification`.

- [ ] **Step 1: Write manifest and resources**

`AndroidManifest.xml`: permissions `INTERNET`, `CAMERA`, `RECORD_AUDIO`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `BIND_NOTIFICATION_LISTENER_SERVICE`, `FOREGROUND_SERVICE`. Application label `@string/app_name` = `Jabrig AI`. Activities `MainActivity` (exported, MAIN/LAUNCHER) and `SettingsActivity`. Service `JabrigNotificationListener` with `android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"` and intent filter `android.service.notification.NotificationListenerService`. `themes.xml`: `Theme.MaterialComponents.DayNight.DarkActionBar` parent requires a Material dependency — use `Theme.Material.Light.NoActionBar` (built into Android) to avoid extra deps.

- [ ] **Step 2: Implement `AndroidPlatformAdapter`**

`TextToSpeech` initialized with `Locale("id")`; `speak()` calls `speak(text, QueueMode.QUEUE, null)`. `listen()` uses `SpeechRecognizer` with an internal `RecognitionListener` and a `CountDownLatch` (5 s timeout), `Intent` from `RecognizerIntent.ACTION_RECOGNIZE_SPEECH`. `setVolume`/`adjustVolume`/`mute`/`unmute` via `AudioManager` `STREAM_MUSIC` with `getStreamMaxVolume()` scaling; clamp 0..1. `pickPhoto()` returns a field set by `MainActivity.onActivityResult()` from camera/gallery intents. `captionPhoto()` returns `"<path> — <caption>"`. `readLatestMessage()` returns `JabrigNotificationListener.lastNotification` (or `""`).

- [ ] **Step 3: Implement `JabrigNotificationListener`**

`onNotificationPosted(StatusBarNotification sbn)` stores `sbn.getNotification().extras.getString(Notification.EXTRA_TEXT, "")` into `lastNotification`. `onNotificationRemoved` clears only if the same text. No speech here — the Activity triggers speech via the adapter to avoid background audio surprises.

- [ ] **Step 4: Implement `SettingsActivity` and `MainActivity`**

`SettingsActivity`: three `EditText` fields (Base URL, API Key, Model) saved to `SharedPreferences` named `jabrig_settings` with keys `llm_base_url`, `llm_api_key`, `llm_model`; defaults `http://127.0.0.1:20130/v1`, empty key, `my9model-free`. `MainActivity`: programmatically build `LinearLayout` with `EditText`, `Kirim`, `Bicara`, `Baca Pesan`, `Volume +/-`, `Foto`, mode/persona `Spinner`s, feedback row, connector row (`Spinner` for telegram/email/whatsapp + target `EditText` + text `EditText` + `Kirim Connector` button), and `TextView` output. The connector row calls `Connector.send(...)` on `TelegramConnector.fromEnvironment()`, `EmailConnector.fromEnvironment()`, or `WhatsAppConnector.fromEnvironment()` and appends `ConnectorResult.message()` to output — on Android these are blank, so the explicit *belum dikonfigurasi* result is shown. Build `NineRouterProvider` from the SharedPreferences values on create; keep a single `JabrigEngine`. Run engine calls on `AsyncTask`/`Thread` with `runOnUiThread` for UI updates. Request `CAMERA`, `RECORD_AUDIO`, and notification-listener permission through `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` from a menu button.

- [ ] **Step 5: Build and verify the APK**

Run: `./gradlew :android:assembleDebug`
Expected: `android/build/outputs/apk/debug/android-debug.apk` exists and `aapt dump badging` (from `/home/nday/android-sdk/build-tools/35.0.0/aapt2` or `aapt`) shows package `ai.jabrig.android` and label `Jabrig AI`. Copy to `releases/Jabrig-AI-debug.apk`.

- [ ] **Step 6: Commit**

```bash
git -C /home/nday/workspace/Jabrig-AI add android/src releases/Jabrig-AI-debug.apk
git -C /home/nday/workspace/Jabrig-AI commit -m "feat(android): installable Jabrig AI APK"
```

---

### Task 8: Telegram bridge

**Files:**
- Create: `telegram-bridge/src/main/java/ai/jabrig/telegram/{Update,TelegramApi,BridgeCommandHandler,TelegramBridge}.java`
- Test: `telegram-bridge/src/test/java/ai/jabrig/telegram/BridgeTest.java`

**Interfaces:**
- Consumes: `JabrigEngine`, `Connector`, `JvmPlatformAdapter`, `IdentityMode`, `PersonaRegistry`, `FeedbackKind`.
- Produces: `record Update(long updateId, long chatId, String text, String photoPath)`; `TelegramApi(String baseUrl, String token)` with `List<Update> getUpdates(long offset)`, `void sendMessage(long chatId,String text)`, `void sendPhoto(long chatId,String path,String caption)`; `BridgeCommandHandler(JabrigEngine engine, PlatformAdapter platform, List<Connector> connectors, Set<Long> allowedChats)` with `String handle(Update update)` returning the reply text or `""` when ignored.

- [ ] **Step 1: Write the failing tests with a local `HttpServer`**

- `disallowedChatGetsNoReply`: allowedChats `Set.of(7690370088L)`, update from `123L` with `/status`; assert `handle(...)` returns `""` and the server's sendMessage hit count stays 0.
- `allowedChatStatusCommandReplies`: update from `7690370088L` with `/status`; reply contains `"Jabrig AI"` and `"mode"`.
- `personaCommandSwitchesPreset`: `/persona ultron` → `engine.persona() == PersonaProfile.ULTRON` and reply mentions `ULTRON`.
- `plainTextGoesThroughEngine`: `"halo"` → reply equals engine output.
- `telegramApiParsesUpdates`: local handler returns one `getUpdates` result JSON with `update_id`, `message.chat.id`, `message.text`; assert parsed `Update` fields.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :telegram-bridge:test`
Expected: compile failure — Telegram classes absent.

- [ ] **Step 3: Implement `TelegramApi` and `Update`**

Base URL default `https://api.telegram.org/bot<token>`; tests pass a local server base URL. `getUpdates(offset)` GET `?offset=<offset>&timeout=5`, parse `result[]` with Gson, extract `message.text` or `message.photo` caption, return `Update` list. `sendMessage`/`sendPhoto` POST form/JSON appropriate for Bot API; throw `IllegalStateException` with status code on non-2xx.

- [ ] **Step 4: Implement `BridgeCommandHandler`**

Ignore updates where `chatId` is not in `allowedChats` or text is blank. Commands: `/start` → welcome with command list; `/mode <nama>` → `IdentityMode.valueOf(upper)` else `SAHABAT`, reply with mode; `/persona <nama>` → `PersonaRegistry.byName`, reply with persona label; `/feedback <kind>` → `engine.feedback().record(...)`; `/status` → `"Jabrig AI — mode: <MODE> — persona: <PERSONA> — LLM: <provider name or fallback>"`; `/reset` → `engine.memory().clear()`; `/volume <action>` → delegate to `platform` via `JvmPlatformAdapter` same verbs as desktop; `/email <target> <teks>` and `/wa <target> <teks>` → find connector by id and `send`. Plain text → `engine.respond(text)`. Photo update → `PhotoCaptionService` style call through engine and reply with caption.

- [ ] **Step 5: Implement `TelegramBridge` main loop**

Read `JABRIG_TELEGRAM_TOKEN` (fail fast with a clear Indonesian message if blank), `JABRIG_ALLOWED_CHATS` default `7690370088` (comma-separated longs), build engine/provider/platform, loop `getUpdates(offset)`, for each update compute reply via `BridgeCommandHandler` and `api.sendMessage(...)`, then `offset = updateId + 1`. Sleep 500 ms on empty result or error; log one line per reply without message bodies.

- [ ] **Step 6: Run tests and build the distribution**

Run: `./gradlew :telegram-bridge:test :telegram-bridge:installDist`
Expected: tests pass; `telegram-bridge/build/install/telegram-bridge/bin/telegram-bridge` exists.

- [ ] **Step 7: Commit**

```bash
git -C /home/nday/workspace/Jabrig-AI add telegram-bridge/src
git -C /home/nday/workspace/Jabrig-AI commit -m "feat(telegram): allowlisted bridge with commands"
```

---

### Task 9: Full build verification, README, GitHub push

**Files:**
- Modify: `README.md`
- Create: `releases/README.md` listing artifacts and checksums

**Interfaces:**
- Consumes: all previous tasks.

- [ ] **Step 1: Run the complete verification suite**

Run:
```
./gradlew clean :core:test :platform-jvm:test :desktop:test :telegram-bridge:test :android:assembleDebug :desktop:installDist :telegram-bridge:installDist
```
Expected: `BUILD SUCCESSFUL`; four test tasks green; APK and both install distributions produced.

- [ ] **Step 2: Smoke-test the built binaries**

Run: `./gradlew :desktop:test :telegram-bridge:test` already covers logic. Additional check: `test -x desktop/build/install/desktop/bin/desktop && test -x telegram-bridge/build/install/telegram-bridge/bin/telegram-bridge && test -s android/build/outputs/apk/debug/android-debug.apk`.

- [ ] **Step 3: Write `README.md`**

Include: what Jabrig AI is; feature matrix across Android/desktop/Telegram; build commands with exact Gradle binary; env var table (`JABRIG_LLM_BASE_URL`, `JABRIG_LLM_API_KEY`, `JABRIG_LLM_MODEL`, `JABRIG_TELEGRAM_TOKEN`, `JABRIG_ALLOWED_CHATS`, `JABRIG_SMTP_*`, `JABRIG_IMAP_*`, `JABRIG_WA_*`, `JABRIG_STT_COMMAND`, `JABRIG_PHOTO_PATH`); how to run desktop and bridge; how to install the APK; note that credentials never go in the repo; note that template fallback answers when 9router is down.

- [ ] **Step 4: Copy artifacts and write checksums**

Copy APK into `releases/` if not already there; write `releases/README.md` with `sha256sum` values of all three artifacts.

- [ ] **Step 5: Create the GitHub repo and push**

Run:
```bash
cd /home/nday/workspace/Jabrig-AI
gh repo create daerubi/Jabrig-AI --public --source=. --remote=origin --push
```
If the repo already exists: `git remote add origin https://github.com/daerubi/Jabrig-AI.git` then `git push -u origin HEAD:main`.

- [ ] **Step 6: Verify the push and report**

Run: `gh repo view daerubi/Jabrig-AI --json url,name,visibility` and `git -C /home/nday/workspace/Jabrig-AI status --short`.
Expected: JSON with `url: https://github.com/daerubi/Jabrig-AI`, `visibility: PUBLIC`, clean working tree. Report the URL to He.
