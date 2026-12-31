# text2emoji

A fast, offline-first Android app that turns plain text into emojis through a floating bubble. Tap the bubble over any app, type what you want to say, and copy the emoji result straight to your clipboard.

## Download

- **GitHub Releases (Beta APK):** [Download `text2emoji-v1.0.0-beta.apk`](https://github.com/OleksSobol/text2emoji/releases/tag/v1.0.0-beta)
- **Google Play:** Coming soon once developer account verification and testing are complete.

## Features

### Built
- **Floating Bubble Overlay**: Draggable, edge-snapping bubble with a bottom `✕` dismiss target and a draggable quick-input popup over any app
- **Quick Settings Tile**: Toggle the floating bubble on or off from your pull-down shade (with a one-tap **Add Quick Settings tile** button on Android 13+)
- **Offline CLDR Emoji Dictionary**: **3,786 words + 1,225 phrases** from Unicode CLDR plus curated everyday phrases, negations, slang synonyms, contractions, and intensifiers (e.g. `"too much laundry"` → `🧺🧺🧺`)
- **Optional On-Device AI**: Built-in **Gemini Nano** (ML Kit GenAI) support on compatible devices, with instant automatic fallback to the offline dictionary
- **Emoji Only / Text + Emoji Modes**: Switch between pure emojis and mixed text + emoji
- **Tap-to-Swap Alternatives**: Tap any highlighted emoji (in the main app or bubble popup) to cycle through suggestions
- **One-Tap Clipboard Copy & Recent History**: Copy straight to your clipboard and re-copy your last 10 translations from persisted history chips
- **Settings Sheet**: System / Light / Dark theme, default translation mode, bubble controls, and clear history
- **Rotation-Safe & Scrollable UI**: Preserves input, mode, and history across screen rotation and works smoothly in landscape

### Coming Next
- **Signed Google Play Release (`.aab`)**
- **Multi-language dictionaries** and custom user shortcuts
- **Broader offline AI options** (optional downloadable model / embeddings)

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3
- **Overlay**: Android `WindowManager` + `ForegroundService` (`SYSTEM_ALERT_WINDOW`) + `TileService`
- **Offline Data**: Unicode CLDR emoji annotations (compact TSV assets) + `SharedPreferences`
- **Optional AI**: ML Kit GenAI Prompt API (Gemini Nano / AICore)
- **Testing**: JUnit (unit tests for translator logic) + physical Android device testing

## Privacy

`text2emoji` works **100% offline** and collects no personal data. See [PRIVACY_POLICY.md](PRIVACY_POLICY.md).

## Roadmap

See [PLAN.md](PLAN.md) for the full phased plan and steps for future versions.

## Build Locally

1. Clone this repository and open it in **Android Studio**.
2. Connect an Android phone (USB or Wireless Debugging) or start an emulator.
3. Click **Run (▶)** to install and launch `text2emoji`.
