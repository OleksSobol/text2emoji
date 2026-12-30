# text2emoji — Project Plan

This plan breaks **text2emoji** into small, testable phases so we can ship a clean first version quickly while learning Kotlin step by step, and keep the architecture ready for future offline AI upgrades.

> **Current status:** Phase 0 complete ✅ · Phase 1 expanding to full **Unicode CLDR** dictionary · Phase 2 complete ✅ (live input, mode toggle, tap-to-swap, copy, history, persistence, Clear button, and rotation/landscape fixes).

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
- [ ] Build the offline dataset pipeline:
  - [x] Start with a curated seed JSON/Kotlin map (common phrases, words, punctuation, slang)
  - [ ] Expand with Unicode **CLDR emoji annotations** (thousands of official emoji names & keywords)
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

- [ ] Build the main screen in Jetpack Compose:
  - [x] Input box with live conversion preview
  - [x] Mode toggle: **`Emoji only`** vs **`Text + Emoji`**
  - [x] **Tap any emoji** in the output to cycle or pick an alternative
  - [x] **One-tap Copy** button with `"Copied!"` feedback
  - [x] Preserve input text and mode across screen rotation (`rememberSaveable`)
  - [x] Proper `lineHeight` scaling for emoji-only and mixed text output
  - [x] **Recent history** list/chips (last ~10 conversions) with quick re-copy
  - [x] Vertical scrolling + keyboard padding (`imePadding`) for landscape mode
- [ ] Add Settings screen / bottom sheet:
  - [ ] Default mode (`Emoji only` / `Text + Emoji`)
  - [ ] Theme (`System` / `Light` / `Dark`)
  - [x] Clear history button
- [x] Persist settings & history locally (SharedPreferences via `AppPreferences`)
- [ ] Add placeholder **"Start Bubble"** card explaining overlay permission (wired up in Phase 3)

---

## Phase 3 — Floating Bubble Overlay & System Integration
Goal: Deliver the signature `text2emoji` bubble experience.

- [ ] Declare and guide users through permissions:
  - [ ] `SYSTEM_ALERT_WINDOW` ("Draw over other apps")
  - [ ] `POST_NOTIFICATIONS` (Android 13+) for the foreground service notification
- [ ] Implement `BubbleOverlayService` (Foreground Service + `WindowManager`):
  - [ ] Persistent low-priority notification with **Pause / Dismiss** actions
  - [ ] Draggable bubble that snaps to the left/right screen edge
  - [ ] Bottom `X` dismiss target when dragging
  - [ ] Quick-input popup card with auto-focused text field & live emoji preview
  - [ ] Mode toggle, tap-to-swap alternatives, and recent history chips inside the popup
  - [ ] One-tap copy to clipboard → `"Copied!"` toast → collapse back to bubble
- [ ] Add bubble size & opacity controls in Settings
- [ ] Add **Quick Settings Tile** (`TileService`) to toggle the bubble from the pull-down shade
- [ ] Test thoroughly on physical device across:
  - [ ] App switching (chat apps, browsers, notes)
  - [ ] Soft keyboard focus & back button dismissal
  - [ ] Screen rotation & dark/light theme changes

---

## Phase 4 — Polish & Google Play Release (v1.0)
Goal: Prepare and publish a clean, compliant v1.0 on Google Play.

- [ ] Create app icon, bubble icon, and splash screen
- [ ] Improve empty states, onboarding flow, and accessibility (content descriptions, touch targets)
- [ ] Review Play Store policy requirements for `SYSTEM_ALERT_WINDOW` and foreground services
- [ ] Write Privacy Policy (easy: app works 100% offline, collects no data)
- [ ] Generate signed release build (`.aab`), test on physical device
- [ ] Prepare Play Store listing (short/full description, screenshots, feature graphic)
- [ ] Publish to Internal Testing → Closed Testing → Production

---

## Phase 5 — Offline AI & Smart Sentence Engine (v2.0)
Goal: Understand full sentences, tone, and idioms completely offline.

- [ ] Benchmark lightweight on-device options:
  - [ ] **Sentence / word embeddings** (e.g., LiteRT/TFLite or ONNX Runtime) matched against precomputed emoji keyword vectors
  - [ ] **Small on-device LLM** (e.g., MediaPipe / Gemini Nano via AICore where supported)
- [ ] Implement `LocalAiTranslator` conforming to `EmojiTranslator`
- [ ] Add hybrid mode: use AI for full-sentence vibes/idioms + fast dictionary fallback
- [ ] Evaluate APK/download size (consider optional in-app model download so base app stays tiny)
- [ ] Add tone/style presets (e.g., `Literal`, `Minimal`, `Playful`, `Story`)

---

## Phase 6 — Future Ideas (v2.x+)
- [ ] Multi-language dictionaries (Spanish, Ukrainian, etc.)
- [ ] Favorite / pinned emoji phrases
- [ ] Custom user shortcuts (map your own word/phrase to an emoji combo)
- [ ] Android Share Sheet integration (`Share text` → `text2emoji` → copy)
- [ ] Optional home screen widget
