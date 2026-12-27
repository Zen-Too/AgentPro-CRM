# AgentPro CRM

Independent CRM & policy workspace for insurance agents in India, built with Kotlin, Jetpack Compose, Material 3, on-device ML Kit OCR, and Firebase (Authentication, Cloud Firestore, Firebase AI Logic).

## Download & Install APK

1. Open the **[Releases](../../releases)** page of this repository.
2. Download **`AgentPro-CRM-debug.apk`** from the latest release.
3. Open the downloaded `.apk` on your Android phone (Android 7.0+) and allow installation when prompted.

## Google Sign-In Setup for Sharing with Others

- GitHub Actions signs the APK with `debug.keystore.base64`, which already matches the SHA-1 (`A1:F8:F1:96:58:DB:CA:7F:D0:29:36:81:6B:1B:B0:0F:29:99:5E:18`) registered in `app/google-services.json`.
- To allow **any** Gmail user (not only test users) to sign in, verify in **Google Cloud Console → APIs & Services → OAuth consent screen** that the publishing status is **In production** (Published).
- If you build the APK yourself on another machine with a different keystore, add that keystore's SHA-1 fingerprint (shown on the app's login screen if sign-in fails) in Firebase Console → Project Settings → Your Android app.

## Independence Notice

AgentPro CRM is an independent productivity tool and is not affiliated with, endorsed by, or owned by LIC of India.
