# Privacy Policy — text2emoji

**Effective date:** December 30, 2026

**text2emoji** is designed to work 100% offline and respects your privacy.

## 1. Data Collection
- **No personal data is collected, transmitted, or shared.**
- text2emoji does **not** request internet permission (`INTERNET`), does **not** use analytics SDKs, and contains **no** ads or third-party trackers.

## 2. How Your Text Is Processed
- All text-to-emoji translation happens **locally on your device** using the bundled offline dictionary (and optionally on-device Gemini Nano via Android AICore when supported and explicitly triggered by you).
- Your typed messages never leave your phone.

## 3. Local Storage
- Your app preferences (theme, default translation mode) and your last 10 copied outputs ("Recent") are stored locally on your device via Android `SharedPreferences`.
- You can clear your recent history at any time from the main screen or **Settings → Clear recent history**, or by uninstalling the app.

## 4. Clipboard Access
- text2emoji **writes** to the system clipboard **only** when you tap **Copy**, **Copy & Close**, or a **Recent** chip.
- text2emoji never reads or monitors your clipboard in the background.

## 5. Permissions Used
- **Display over other apps (`SYSTEM_ALERT_WINDOW`)**: Optional. Used only if you enable the floating bubble to open the converter over other apps.
- **Notifications (`POST_NOTIFICATIONS`) & Foreground Service (`FOREGROUND_SERVICE_SPECIAL_USE`)**: Optional. Used only while the floating bubble is active to show a persistent low-priority notification with a **Stop** action as required by Android.

## 6. Contact
If you have questions about this Privacy Policy, please open an issue in the project repository.
