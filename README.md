# text2emoji

An Android app that turns plain text into emojis.

## Features

### Built So Far
- **Live Text-to-Emoji Preview**: Instant offline translation as you type
- **Emoji Only / Text + Emoji Modes**: Switch between pure emojis and mixed text + emoji
- **One-Tap Clipboard Copy**: Copy results straight to your clipboard with `"Copied!"` feedback
- **Offline Seed Dictionary**: Phrase-first matching, slang synonyms, contractions, stopwords, and simple stemming
- **Rotation-Safe State**: Preserves your text and selected mode across screen rotation

### Planned
- **Tap-to-Swap Alternatives**: Tap any generated emoji to pick another suggestion
- **Recent History**: Quick chips to re-copy past translations
- **Expanded Offline Dictionary**: Full Unicode CLDR emoji annotations dataset
- **Floating Bubble Overlay**: Draggable edge-snapping bubble accessible over any app
- **Quick Settings Tile**: Toggle the bubble from the notification shade
- **Future Offline AI**: Pluggable `EmojiTranslator` interface ready for on-device sentence understanding

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3
- **Overlay (Planned)**: Android `WindowManager` + `ForegroundService` (`SYSTEM_ALERT_WINDOW`)
- **Storage (Planned)**: Local JSON/SQLite dictionary + DataStore/SharedPreferences for settings & history
- **Testing**: JUnit (unit tests for translator logic) + Android device testing

## Roadmap

See [PLAN.md](PLAN.md) for the full phased plan and steps for future versions.

## Getting Started

The app is open source and will be available in **GitHub Releases** as well as on **Google Play** once approved.

To build and run it locally:
1. Clone this repository and open it in **Android Studio**.
2. Connect an Android phone (USB or Wireless Debugging) or start an emulator.
3. Click **Run (▶)** to install and launch `text2emoji`.
