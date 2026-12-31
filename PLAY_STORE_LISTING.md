# Google Play Store Listing & Compliance Notes

## Short Description (max 80 chars)
Turn any text into emojis fast, offline, and with a floating chat bubble.

## Full Description
Express yourself faster with **text2emoji** — an instant, 100% offline text-to-emoji converter with a floating bubble that works right over your favorite chat apps.

**Key Features**
- **Instant offline translation:** Converts words, phrases, slang, and punctuation using a built-in dictionary of 3,800+ words and 2,100+ phrases.
- **Tap to swap alternatives:** Highlighted emojis offer multiple options — tap any emoji to cycle through alternatives until it matches your vibe.
- **Two modes:** Switch between **Emoji only** and **Text + Emoji** anytime.
- **Floating Bubble:** Start the optional floating bubble (or toggle it from Quick Settings) to convert and copy emojis without leaving Messages, WhatsApp, or any app.
- **On-device AI (supported devices):** Optionally enhance full sentences using on-device Gemini Nano.
- **Private by design:** Works completely offline. No account, no internet permission, no ads, and no tracking.

## Google Play Console Policy Declarations
- **Data Safety:** No user data collected or shared.
- **`FOREGROUND_SERVICE_SPECIAL_USE` (`BubbleOverlayService`):**
  - *Subtype:* User-initiated floating overlay bubble for quick text-to-emoji conversion over other apps.
  - *Why it cannot be deferred/WorkManager:* The service displays an interactive `WindowManager` overlay bubble requested explicitly by the user (via the in-app **Start Bubble** button or Quick Settings tile) and provides an ongoing notification with a **Stop** action.
- **`SYSTEM_ALERT_WINDOW`:**
  - Optional permission requested only when the user chooses to enable the floating bubble; core in-app conversion works without it.
