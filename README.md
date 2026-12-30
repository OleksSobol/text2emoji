# text2emoji

A simple, fast Android app that turns plain text into emojis through a floating bubble. Tap the bubble, type what you want to say, and copy the emoji result straight to your clipboard.

## Features (Planned)

- **Floating Bubble Overlay**: Draggable edge-snapping bubble accessible over any app
- **Quick Popup & Clipboard Copy**: Type, preview live, and tap once to copy
- **Offline Dictionary Engine**: Fast, private, zero-cost translation using Unicode CLDR keywords, phrases, and slang synonyms
- **Tap-to-Swap Alternatives**: Tap any generated emoji to pick another suggestion
- **Emoji Only / Mixed Modes**: Choose pure emojis or text + emoji
- **Recent History & Quick Settings Tile**: Re-copy past translations and toggle the bubble from the shade
- **Future Offline AI**: Pluggable translator architecture ready for on-device sentence understanding

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3
- **Overlay**: Android `WindowManager` + `ForegroundService` (`SYSTEM_ALERT_WINDOW`)
- **Storage**: Local JSON/SQLite dictionary + DataStore/SharedPreferences for settings & history
- **Testing**: JUnit (unit tests for translator logic) + Android device testing

## Roadmap

See [PLAN.md](PLAN.md) for the full phased plan and steps for future versions.

## Getting Started

> Android project scaffolding is next (Phase 1 in [PLAN.md](PLAN.md)).

To build and test on a physical Android phone:
1. Install **Android Studio** (includes Android SDK, Gradle support, and `adb`).
2. Enable **Developer Options** and **USB Debugging** (or **Wireless Debugging**) on your phone.
3. Connect the phone via USB (or pair over Wi-Fi) and run the app from Android Studio.
