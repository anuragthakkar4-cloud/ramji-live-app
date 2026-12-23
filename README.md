# Ramji Live App (`com.ramjilive.app`)

Android screen and YouTube Live streaming app built with **Kotlin 2.3.21**, **Jetpack Compose**, **Material 3** (saffron/amber & charcoal theme), and **RootEncoder 2.8.2**, optimized for **Lenovo Legion Tab** and **Farming Simulator 18 (FS 18)** landscape gaming.

## Key Capabilities

- **Android 14/15/16 MediaProjection Compliance**: Declares `FOREGROUND_SERVICE_MEDIA_PROJECTION` and `FOREGROUND_SERVICE_MICROPHONE`, calls `ServiceCompat.startForeground(...)` synchronously before acquiring `MediaProjection`, requests fresh consent per session, and registers `MediaProjection.Callback` (`onStop`, `onCapturedContentResize`).
- **RootEncoder 2.8.2 Engine**: Instantiates `GenericStream`, `ScreenSource`, `MixAudioSource`, `InternalAudioSource`, and `MicrophoneSource` inside `StreamingForegroundService`.
- **Three Streaming Modes**:
  1. **YouTube Quick Stream Key**: RTMPS primary, RTMPS backup, or optional plain RTMP fallback.
  2. **YouTube OAuth 2.0 (Optional)**: Configure `YOUTUBE_OAUTH_CLIENT_ID` in `local.properties` for PKCE browser auth + LiveBroadcast creation.
  3. **Custom RTMP / RTMPS**: Direct ingest URL + optional stream key with validation.
- **Lenovo Legion Tab / FS 18 Optimization**: 1080p60 & 720p60 landscape presets, two-pane tablet layout, GL force-render for steady FPS, and FS 18 auto-pinned in the Universal App Drawer.
- **Reliability & Safety**: Pre-Flight Health Check, adaptive bitrate controller, exponential backoff auto-reconnect (max 5 retries), draggable edge-snapping floating bubble with Privacy Pause, and key-redacted crash/event logging.
- **Bilingual UI**: Instant Hindi / English toggle + 60-second onboarding wizard.

## Build Toolchain

- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`
- Android Gradle Plugin `8.9.1`
- Gradle `8.11.1`
- Kotlin `2.3.21` (`compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }`)
- RootEncoder `com.github.pedroSG94.RootEncoder:library:2.8.2` (JitPack)

See [DISTRIBUTION.md](DISTRIBUTION.md) for Windows PowerShell setup, GitHub Actions CI/CD, signing secrets, and sideloading instructions.
