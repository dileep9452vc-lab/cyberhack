# AI Screen Assistant (Android)

Ultra-minimal, lightweight Android screen assistant built with **Kotlin**, **Jetpack Compose**, **MediaProjection**, **Google ML Kit OCR (English + Hindi/Devanagari)**, **Room**, **DataStore**, **Android Keystore**, and a unified multi-provider AI layer (**Gemini**, **OpenAI-Compatible**, **Anthropic**, **Custom Endpoint**).

## Design & Safety Guarantees
- Screen capture always requires explicit user consent via `MediaProjectionManager`.
- Visible persistent foreground notification includes an immediate **Stop** action.
- No accessibility service misuse, no simulated taps, no hidden recording, and no automatic answer submission.
- API credentials are encrypted using **Android Keystore (AES-256-GCM)** and never logged or backed up.
- All local OCR runs on-device before any structured text is transmitted to your configured AI provider.

## Android 14 / 15 Compliance Notes
- Declares `FOREGROUND_SERVICE_MEDIA_PROJECTION`.
- Registers `MediaProjection.Callback` **before** creating the `VirtualDisplay`.
- Calls `startForeground(..., ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)` prior to calling `getMediaProjection()`.
- Handles rotation and display density changes by recreating the `VirtualDisplay` surface cleanly.
- Releases `VirtualDisplay`, `ImageReader`, and `MediaProjection` immediately when stopped.

## Project Structure
- `domain/Models.kt` — Structured question, AI response JSON, provider config, and UI state models
- `capture/FrameComparator.kt` — Downscaled grayscale frame-diff detector
- `capture/ScreenCaptureService.kt` — MediaProjection foreground capture engine
- `ocr/QuestionRecognitionEngine.kt` — ML Kit Latin + Devanagari OCR & MCQ parser
- `ai/AiProvider.kt` — Unified AI interface + strict JSON schema validator
- `ai/GeminiProvider.kt` — Google Gemini REST provider
- `ai/OpenAiCompatibleProvider.kt` — OpenAI-compatible & Custom endpoint provider
- `ai/AnthropicProvider.kt` — Anthropic Claude provider
- `overlay/OverlayService.kt` — Minimal transparent draggable floating overlay
- `data/SecureCredentialStore.kt` — Android Keystore AES-256-GCM secret storage
- `data/SettingsRepository.kt` — DataStore user preferences
- `data/AssistantDatabase.kt` — Room response history & cache database
- `ui/` — Jetpack Compose Main, Config, History screens & MVVM ViewModel

## Testing Instructions
1. Open the project in **Android Studio Ladybug (2024.2+)** with JDK 17.
2. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
3. Install on a physical device or emulator (API 26–35):
   ```bash
   ./gradlew installDebug
   ```
4. Grant **Display over other apps**, configure your AI provider and API key in **Config**, and tap **Start** to authorize screen capture.

## Release APK Build
1. Configure a production keystore in `local.properties` or Gradle signing config (replace the debug signing reference in `app/build.gradle.kts`).
2. Build minified release APK:
   ```bash
   ./gradlew assembleRelease
   ```
   Output APK: `app/build/outputs/apk/release/app-release.apk`

## Android Chrome / Cookie Error Note
- If you see *"Action required to load your app. It looks like your browser is blocking a required security cookie"*, that comes from saving or opening a hosted preview URL in a cookie-blocked mobile browser—not from this app's code.
- Use the **Standalone HTML** download (`AIScreenAssistant-Dashboard.html`) for a zero-cookie offline dashboard in Chrome on Android, or build this native Android project for system-wide overlay and `MediaProjection` capture.
