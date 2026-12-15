# Gemini timetable scanning

The scanner is available at Settings > AI Timetable Scanning. A student selects the original timetable PDF or a photo; Gemini reconstructs the visible table and NextBell displays a review-only preview. It does not replace or update the active weekly schedule.

## Architecture

- Android uses Firebase AI Logic with the Gemini Developer API backend.
- The original PDF or image is sent as multimodal input; the app does not run a separate OCR pass first.
- The JSON response can contain class entries, course codes, faculty, rooms, groups, recurrence and explicitly printed roll/PRN ranges.
- The scanner rejects empty or incomplete rows for the preview.
- The model ID is pinned in TimetableAiExtractor.MODEL_ID so model upgrades can be deliberate and regression-tested.
- Firebase App Check is initialised before Firebase AI Logic: Debug provider for debug builds and Play Integrity for release builds.

## Firebase project setup

The repository does not include a Gemini API key or Firebase project credential. Configure the Firebase project used by NextBell:

1. Register the Android app with package name com.nealaringale.nextbell in the Firebase project.
2. In Firebase Console, open AI Services > AI Logic (the exact menu wording may vary), enable Firebase AI Logic and choose the Gemini Developer API backend.
3. Download the Android app's google-services.json.
4. For local builds, place the file at android/app/google-services.json. The repository .gitignore already excludes it; do not commit it.
5. For GitHub Actions, Base64-encode the file and add an Actions repository secret named NEXTBELL_GOOGLE_SERVICES_JSON_BASE64. The Android workflow decodes this secret into the expected path when it is present.
6. Build and install a debug APK. Find the App Check debug token in Logcat and register that exact token under Firebase Console > App Check > Apps > Manage debug tokens.
7. Before production use, register the app with Play Integrity in App Check using the correct signing certificate fingerprint. Confirm that the Play app and Firebase project are linked before enforcing App Check for Firebase AI Logic.

The Android app can compile without google-services.json, but Gemini scanning will report that Firebase is not configured. A successful build does not prove that live Gemini requests work.

## Why there is no Gemini API key in the app

Do not paste an AI Studio key into Java source, Gradle files, resources or BuildConfig. A key packaged inside an APK can be extracted. Firebase AI Logic is the client SDK/proxy path intended for mobile apps and adds App Check protection for Gemini requests. Keep Firebase project configuration and server credentials out of Git.

## Input and review limits

- Supported inputs: PDF, JPG, PNG and WEBP.
- Maximum upload size enforced by the Android scanner: 18 MB.
- Review every detected subject, time, batch, room and faculty against the original. Illegible or ambiguous entries must be corrected before use.
- This first scanner branch intentionally does not activate the preview into the live timetable. That integration should be added only after extraction is tested against real college timetables and group/roll-range mapping is verified.

## CI and verification

GitHub Actions runs the Android debug build, unit tests and lint on this branch. CI can compile the scanner without Firebase credentials; live inference requires a valid Firebase project, enabled AI Logic backend and configured App Check. Test using a real device and original college timetable PDFs/photos before treating the feature as production-ready.
