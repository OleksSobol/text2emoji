# text2emoji — Project Plan

This plan breaks **text2emoji** into small, testable phases so we can ship a clean first version quickly while learning Kotlin step by step, and keep the architecture ready for future offline AI upgrades.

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
- [ ] Install Android Studio + Android SDK and verify running a hello-world app on a physical phone

---

## Phase 1 — Core Translator Engine (Pure Kotlin)
Goal: Make text-to-emoji translation work reliably *before* worrying about bubbles or permissions.

- [ ] Create Android project structure (`app` module, Kotlin + Jetpack Compose + Material 3)
- [ ] Define core models (`TranslationMode`, `TranslatedToken`, `TranslationResult`) and `EmojiTranslator` interface
- [ ] Build the offline dataset pipeline:
  - [ ] Start with a curated seed JSON (common phrases, words, punctuation, slang)
  - [ ] Expand with Unicode **CLDR emoji annotations** (thousands of official emoji names & keywords)
  - [ ] Add **phrase table** (multi-word matches like `"what do you want"`, `"on my way"`, `"good morning"`)
  - [ ] Add **synonym / slang map** (`"wanna"` → `"want"`, `"u"` → `"you"`, `"rn"` → `"now"`, etc.)
  - [ ] Add **stopword list** for `Emoji only` mode
- [ ] Implement `DictionaryTranslator`:
  - [ ] Normalize text & expand contractions (`"don't"` → `"do not"`)
  - [ ] Longest-phrase-first matching (3–4 words → 2 words → 1 word)
  - [ ] Basic stemming (`"running"` → `"run"`, `"dogs"` → `"dog"`)
  - [ ] Punctuation mapping (`?` → `❓`, `!` → `❗`, `...` → `💭`)
  - [ ] Return primary emoji + top 3–5 alternatives per token
- [ ] Write JUnit unit tests for edge cases, modes, and phrase priority

---

## Phase 2 — Main App UI (In-App Playground & Setup)
Goal: Have a usable, testable app on your phone right away.

- [ ] Build the main screen in Jetpack Compose:
  - [ ] Input box with live conversion preview
  - [ ] Mode toggle: **`Emoji only`** vs **`Text + Emoji`**
  - [ ] **Tap any emoji** in the output to cycle or pick an alternative
  - [ ] **One-tap Copy** button with `"Copied!"` feedback
  - [ ] **Recent history** list/chips (last ~10 conversions) with quick re-copy
- [ ] Add Settings screen / bottom sheet:
  - [ ] Default mode (`Emoji only` / `Text + Emoji`)
  - [ ] Theme (`System` / `Light` / `Dark`)
  - [ ] Clear history button
- [ ] Persist settings & history locally (DataStore / SharedPreferences)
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
