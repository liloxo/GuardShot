# GuardShot

Personal Android anti-theft app (Crook Catcher–style) for **your own phone only**.

When someone enters the wrong PIN, password, or pattern, GuardShot:

1. Takes a front-camera selfie
2. Records GPS (if available)
3. Saves everything in an on-device timeline
4. Optionally emails the photo to you via Gmail App Password

No accounts, no server, no subscription.

## Requirements

- Android phone (API 26+)
- Screen lock that uses **PIN, password, or pattern** (fingerprint-only unlocks are not reported by Android)
- Flutter SDK to build/sideload

## Build & install

```bash
flutter pub get
flutter run
# or
flutter build apk --debug
adb install build/app/outputs/flutter-apk/app-debug.apk
```

## First-run setup

1. Open **Setup** and grant camera, location, and notifications
2. Enable **Device admin** (required to detect failed unlocks)
3. Disable battery optimizations for GuardShot
4. Arm protection on the home screen
5. Optional: use **Test capture** to verify the camera
6. Optional: in Settings, add your Gmail + [App Password](https://myaccount.google.com/apppasswords) for email alerts

## Test a failed unlock

1. Arm protection
2. Lock the phone
3. Enter a wrong PIN/pattern (Android usually needs ≥4 digits/dots)
4. Unlock correctly and open GuardShot → Timeline

## Limits (same class as commercial apps)

- Does not fire on biometric-only failures
- After reboot, unlock once so Android resumes normal lock reporting
- Some OEMs aggressively kill background work — use the battery exemption step
- Android may show a brief camera-in-use indicator while capturing

## Privacy

Evidence stays in the app’s private storage on your phone. Optional email is sent from your Gmail to yourself; nothing is uploaded to a GuardShot backend (there isn’t one).
