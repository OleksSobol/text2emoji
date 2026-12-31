# text2emoji — Project Plan

This plan breaks **text2emoji** into small, testable phases so we can ship a clean first version quickly while learning Kotlin step by step, and keep the architecture ready for future offline AI upgrades.

> **Current status:** Phase 0–3 complete ✅ (3,786 CLDR words + 1,225 CLDR phrases + 1,121 popular phrases) · Phase 4 in progress (app icon, splash, accessibility, `PRIVACY_POLICY.md`, `PLAY_STORE_LISTING.md` done; remaining: screenshots/graphic, signed `.aab`, Play Store rollout) · Phase 5 started (on-device Gemini Nano via `GeminiNanoTranslator`).

---

## Core Architecture Principles

- **Clean separation**: Keep translation logic pure Kotlin (no Android UI imports) so it is easy to read, learn, and unit test.
- **Pluggable translator interface**: Define an `EmojiTranslator` interface from day one:
  - Phase 1–2: `DictionaryTranslator` (fast, 100% offline, huge keyword + phrase dataset)
  - Future (Phase 5): `LocalAiTranslator` (on-device model / semantic embeddings) with dictionary fallback
- **Minimal permissions**: Only request what the bubble strictly needs (`SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS` on Android 13+, and foreground service type).

---

## Phase 0 — Setup & Foundations ✅
- [x] Pick app name (`text2emoji`)
- [x] Choose tech stack (**Kotlin + Jetpack Compose**)
- [x] Initialize git repository
- [x] Write `README.md` and `PLAN.md`
- [x] Install Android Studio + Android SDK and verify running a hello-world app on a physical phone

---

## Phase 1 — Core Translator Engine (Pure Kotlin)
Goal: Make text-to-emoji translation work reliably.

- [x] Create Android project structure (`app` module, Kotlin + Jetpack Compose + Material 3)
- [x] Define core models (`TranslationMode`, `TranslatedToken`, `TranslationResult`) and `EmojiTranslator` interface
- [x] Build the offline dataset pipeline:
  - [x] Start with a curated seed JSON/Kotlin map (common phrases, words, punctuation, slang)
  - [x] Expand with Unicode **CLDR emoji annotations** (3,805 words + 1,225 phrases)
  - [x] Add **phrase table** (multi-word matches like `"what do you want"`, `"on my way"`, `"good morning"`)
  - [x] Add **synonym / slang map** (`"wanna"` → `"want"`, `"u"` → `"you"`, `"rn"` → `"now"`, etc.)
  - [x] Add **stopword list** for `Emoji only` mode
- [x] Implement `DictionaryTranslator`:
  - [x] Normalize text & expand contractions (`"don't"` → `"do not"`)
  - [x] Longest-phrase-first matching (3–4 words → 2 words → 1 word)
  - [x] Basic stemming (`"running"` → `"run"`, `"dogs"` → `"dog"`)
  - [x] Punctuation mapping (`?` → `❓`, `!` → `❗`, `...` → `💭`)
  - [x] Return primary emoji + top 3–5 alternatives per token
- [x] Write JUnit unit tests for edge cases, modes, and phrase priority

---

## Phase 2 — Main App UI (In-App Playground & Setup)
Goal: Have a usable, testable app on your phone right away.

- [x] Build the main screen in Jetpack Compose:
  - [x] Input box with live conversion preview
  - [x] Mode toggle: **`Emoji only`** vs **`Text + Emoji`**
  - [x] **Tap any emoji** in the output to cycle or pick an alternative
  - [x] **One-tap Copy** button with `"Copied!"` feedback
  - [x] Preserve input text and mode across screen rotation (`rememberSaveable`)
  - [x] Proper `lineHeight` scaling for emoji-only and mixed text output
  - [x] **Recent history** list/chips (last ~10 conversions) with quick re-copy
  - [x] Vertical scrolling + keyboard padding (`imePadding`) for landscape mode
- [x] Add Settings screen / bottom sheet:
  - [x] Default mode (`Emoji only` / `Text + Emoji`)
  - [x] Theme (`System` / `Light` / `Dark`)
  - [x] Clear history button
- [x] Persist settings & history locally (SharedPreferences via `AppPreferences`)
- [x] Add **"Start Bubble"** card explaining overlay permission (wired up in Phase 3)

---

## Phase 3 — Floating Bubble Overlay & System Integration
Goal: Deliver the signature `text2emoji` bubble experience.

- [x] Declare and guide users through permissions:
  - [x] `SYSTEM_ALERT_WINDOW` ("Draw over other apps")
  - [x] `POST_NOTIFICATIONS` (Android 13+) for the foreground service notification
- [x] Implement `BubbleOverlayService` (Foreground Service + `WindowManager`):
  - [x] Persistent low-priority notification with **Pause / Dismiss** actions
  - [x] Draggable bubble that snaps to the left/right screen edge
  - [x] Bottom `X` dismiss target when dragging
  - [x] Quick-input popup card with auto-focused text field & live emoji preview (draggable header)
  - [x] Mode toggle & tap-to-swap alternatives inside the popup
  - [x] One-tap copy to clipboard → `"Copied!"` toast → collapse back to bubble
  - [x] Auto-minimize app when starting the bubble
- [x] Add bubble size & opacity controls in Settings
- [x] Add **Quick Settings Tile** (`TileService`) to toggle the bubble from the pull-down shade (with Android 13+ **Add Quick Settings tile** button)
- [ ] Test thoroughly on physical device across:
  - [ ] App switching (chat apps, browsers, notes)
  - [ ] Soft keyboard focus & back button dismissal
  - [ ] Screen rotation & dark/light theme changes

---

## Phase 4 — Polish & Google Play Release (v1.0)
Goal: Prepare and publish a clean, compliant v1.0 on Google Play.

- [x] Create app icon, bubble icon, and splash screen
- [x] Improve empty states, onboarding flow, and accessibility (content descriptions, touch targets)
- [x] Review Play Store policy requirements for `SYSTEM_ALERT_WINDOW` and foreground services
- [x] Write Privacy Policy (easy: app works 100% offline, collects no data)
- [x] Generate signed release build (`.aab`), test on physical device
- [x] Draft Play Store listing text & compliance declarations (`PLAY_STORE_LISTING.md`)
- [x] Capture Play Store screenshots and create feature graphic
- [ ] Publish to Internal Testing → Closed Testing → Production

---

## Phase 5 — Offline AI & Smart Sentence Engine (v2.0)
Goal: Understand full sentences, tone, and idioms completely offline.

- [ ] Benchmark lightweight on-device options:
  - [ ] **Sentence / word embeddings** (e.g., LiteRT/TFLite or ONNX Runtime) matched against precomputed emoji keyword vectors
  - [x] **Small on-device LLM** (Gemini Nano via ML Kit GenAI Prompt API in `GeminiNanoTranslator` where supported)
- [ ] Implement `LocalAiTranslator` conforming to `EmojiTranslator`
- [ ] Add hybrid mode: use AI for full-sentence vibes/idioms + fast dictionary fallback
- [ ] Evaluate APK/download size (consider optional in-app model download so base app stays tiny)
- [ ] Add tone/style presets (e.g., `Literal`, `Minimal`, `Playful`, `Story`)

---

## Phase 6 — Future Ideas (v2.x+)
- [ ] Multi-language dictionaries (Spanish, Ukrainian, etc.)
- [ ] Favorite / pinned emoji phrases
- [ ] Custom user shortcuts (map your own word/phrase to an emoji combo)
- [x] Android Share Sheet integration (`Share text` / text selection → `text2emoji` → copy)
- [ ] Optional home screen widget
