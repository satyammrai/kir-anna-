# KiranaBill — Google Play Store Launch Checklist

> **App Identity**
> - **App Name:** KiranaBill (10 chars — compliant with Play 30-char limit)
> - **Package Name (`applicationId`):** `com.aistudio.kiranabill.vkpzqw`
> - **Version:** `1.1` (`versionCode = 2`)
> - **Min Android Version:** Android 7.0 (API 24)
> - **Target SDK:** API 37
> - **Firebase Project:** `gen-lang-client-0764575756`

Because publishing to Google Play requires your own **Google Play Developer account**, upload keystore, legal declarations, and review approval, you complete the final upload in **Google Play Console**. Everything inside the app code is already prepared.

---

## 1. Build & Export the Signed App Bundle (`.aab`)

1. Open your **AI Studio Settings / Export menu** and export the **AAB** (Android App Bundle) for Google Play, **or** export the project ZIP and build locally with Android Studio (`Build → Generate Signed Bundle / APK → Android App Bundle`).
2. Save your **upload keystore (`.jks`)** and passwords safely — you will need the same key for future app updates.
3. **Important for Google Sign-In in Production:** After enabling **Play App Signing** in Google Play Console, copy the **App Signing Key Certificate SHA-1 & SHA-256** from *Setup → App integrity* and add both fingerprints to **Firebase Console → Project Settings → Android App (`com.aistudio.kiranabill.vkpzqw`)**, then re-download `google-services.json` if needed. Without the Play signing SHA-1, Google Sign-In will fail for Play Store installs!

---

## 2. Store Listing Assets

- **Title (≤ 30 chars):** `KiranaBill`
- **Short Description (≤ 80 chars):** `Smart digital billing, barcode scan, UPI QR, Udhar & reports for kirana stores.`
- **Full Description:** Highlight barcode scanning, loose-item weight billing, UPI QR checkout, WhatsApp bill sharing, Udhar ledger, daily sales reports, and Google cloud backup.
- **App Icon (512 × 512 PNG):** Exported from your KiranaBill logo (`kiranabill_app_logo_1798353539693.jpg`).
- **Feature Graphic (1024 × 500 PNG):** Required by Play Console.
- **Screenshots:** At least 2 phone screenshots (recommended: Bill screen, UPI QR checkout, Udhar ledger, Reports).

---

## 3. Permissions & Policy Verification

KiranaBill already follows Google Play Developer Program minimization rules:

| Permission | Declared | Purpose |
| :--- | :--- | :--- |
| `INTERNET` | Yes | Google Sign-In and Firebase Firestore cloud sync |
| `ACCESS_NETWORK_STATE` | Yes | Network connectivity check |
| `CAMERA` | Yes (optional hardware) | Barcode scanning (manual entry works without camera) |
| `VIBRATE` | Yes | Haptic feedback on barcode scan |
| Broad storage / media (`READ_MEDIA_*`, `READ_EXTERNAL_STORAGE`) | **No** | Not needed — receipts/backups use `FileProvider` share intents |
| Location / SMS / Call Log / Contacts | **No** | Not used |

---

## 4. Data Safety Form Answers (Play Console)

Disclose all user data collected/synced via Firebase Auth & Firestore:

- **Does your app collect or share any user data?** Yes
- **Is data encrypted in transit?** Yes (HTTPS / TLS via Firebase)
- **Can users request data deletion?** Yes (provide your support email / deletion page URL)
- **Data types collected:**
  - **Personal info:** Name, email address (Google Sign-In account), optional shop phone/address/GST entered by the user
  - **Financial / Purchase history:** Store bills, sales totals, Udhar balances entered by the shopkeeper
  - **App activity:** Basic store counters (bill count, product count, last active date) for the owner admin summary
  - **Camera (ephemeral):** Processed on-device via ML Kit strictly for barcode scanning (images are **not** uploaded or stored)
- **Data sharing:** None with third-party advertisers or data brokers.

---

## 5. Privacy Policy & Account Deletion URL

Google Play requires a **publicly hosted Privacy Policy URL** before production rollout. Make sure your policy clearly mentions:
- Google Sign-In (name, email, user ID)
- Cloud storage of shop profile, products, bills, and Udhar ledger in Google Firebase Firestore
- On-device barcode scanning using Camera (no photo uploads)
- Optional user-triggered WhatsApp/UPI intents
- Contact email for account/data deletion requests (`satya.dcee@gmail.com` or your preferred support email)

---

## 6. Create Release & Roll Out

1. Sign in to **Google Play Console** → **Create app** (`KiranaBill`, Free, App, Category: Business).
2. Complete all **App content** tasks (Privacy Policy, Data Safety, Ads declaration: *No ads*, Target audience: *18+*, Content rating questionnaire).
3. Go to **Testing → Internal testing** (recommended first!) → Upload your signed `.aab` (`versionCode 2`, `versionName 1.1`).
4. Install on your Android phone via the Play testing link and verify:
   - Google Sign-In works with Play App Signing SHA-1 added
   - Camera barcode scanner & loose-item billing work
   - UPI ₹1 test payment QR works
   - Creating a bill updates **Reports** and **Shop Settings → Owner Admin Panel** (visible only to `satya.dcee@gmail.com`)
5. Once verified (and any required closed-testing window for new personal Play accounts is completed), promote the release to **Production**.
