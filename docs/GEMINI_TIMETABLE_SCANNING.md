# Gemini timetable scanning and activation

NextBell can import a timetable from an original PDF or photo, reconstruct the schedule with Gemini, let the student review and correct the result, and activate the imported timetable across the app.

## Student workflow

1. Open **Settings → AI Timetable Scanning**.
2. Select an original timetable PDF or a clear JPG, PNG or WEBP photo. CSV and TXT/TSV are supported through the deterministic local parser.
3. Gemini reads the original PDF/image as a visual document and returns a structured timetable draft.
4. Check the detected institution, programme, term, weekdays, times, subjects, codes, faculty, rooms, groups, practical rotations and printed roll/PRN ranges.
5. Correct any unclear rows in the review screen. Choose the student's group or enter the roll/PRN when the timetable contains explicit identifier ranges.
6. Select **Use this timetable** to activate the reviewed schedule. The current schedule is not replaced while the scan is running or while the student is reviewing it.
7. The imported timetable is then used by Home, Week, attendance, class reminders, live class notifications and the Android home-screen widget.
8. Open the same screen to edit/add classes, replace the import, reactivate the saved import, or switch back to the previous built-in college timetable. Switching back does not delete the imported timetable.

## Extraction behavior

- PDF and image files are sent as multimodal input through Firebase AI Logic. The app does not flatten a document into OCR text before asking Gemini to interpret its layout.
- The prompt directs Gemini to inspect all pages, weekday columns, time rows, merged cells, course legends, faculty labels, room labels and subgroup information.
- An occupied cell spanning multiple time rows should become one event with the full start/end time.
- Parallel practical groups are split only when the printed course, group and room lists are clearly aligned and contain the same number of items.
- Roll/PRN ranges are copied only when the source timetable explicitly prints both endpoints. NextBell does not infer a student's batch from an absent or ambiguous range.
- The result is constrained to JSON and independently validated by the Android app.
- Repeated model detections are deduplicated. Overlapping sessions for the same audience are rejected before activation; parallel sessions for distinct groups are allowed.
- Saturday recurrence supports `WEEKLY`, `FIRST_AND_THIRD_SATURDAY` and `SECOND_AND_FOURTH_SATURDAY`.
- CSV/TXT imports use the local parser and do not consume Gemini requests.
- Manual entry and edits are available after import. Saving a change refreshes class alarms, the live notification and the widget.

## Schedule storage and sync

- The imported timetable is stored in the app's `nextbell_profile` preferences using schema-versioned JSON.
- The previous built-in college selection is retained so the student can switch back without losing the custom schedule.
- Local NextBell backups include the imported timetable because they export the app's preferences.
- When the student is signed in to NextBell Cloud, the timetable JSON, selected group and previous college choice are synchronized with the account's settings record.
- Existing built-in NMIET and DYPIT timetable data is not edited or overwritten by importing a custom schedule.
- The timetable is activated only after review and validation.

## Firebase project setup

The repository intentionally contains no Gemini API key and no private `google-services.json`.

1. Open the Firebase project used by NextBell and register the Android application ID `com.nealaringale.nextbell`.
2. In Firebase Console, open **AI Services → AI Logic**, enable Firebase AI Logic and select the **Gemini Developer API** backend.
3. Download that Android app's `google-services.json`.
4. For local Android Studio builds, place it at `android/app/google-services.json`. This path is excluded by the repository's `.gitignore`; never commit it.
5. For GitHub Actions, Base64-encode the same file and add a repository Actions secret named `NEXTBELL_GOOGLE_SERVICES_JSON_BASE64`. The Android workflow writes the secret into `android/app/google-services.json` during CI when the secret is present.
6. For a debug install, read the Firebase App Check debug token from Android Logcat and register that exact token in **Firebase Console → App Check → Apps → Manage debug tokens**.
7. Before production distribution, register the Android app with Play Integrity in Firebase App Check and configure the correct Play signing certificate / Play Integrity setup.

Firebase AI Logic uses the Gemini Developer API backend through Firebase's proxy and App Check. Do not put an AI Studio API key in Java source, Gradle files, resources or BuildConfig; a key packaged in an APK can be extracted.

Firebase automatically enforced App Check for Firebase AI Logic across projects on 2 November 2026. A debug build therefore needs an allow-listed debug token for development requests. Production users need a production attestation provider such as Play Integrity.

## Model and limits

- Model ID: `gemini-3.8-flash`.
- Accepted AI file types: PDF, JPG, PNG and WEBP.
- Maximum file size enforced by the app: 18 MB.
- CSV, TSV and TXT imports use the local deterministic parser.
- The application can compile without `google-services.json`, but live Gemini requests will report Firebase as unconfigured.
- GitHub Actions verifies compilation, unit tests, lint and APK packaging. Live inference still requires an enabled Firebase AI Logic backend, a correctly registered App Check provider/token, an internet connection and available model quota.
- A correct build does not prove that a particular institution's timetable was perfectly reconstructed. Verify the review against the original timetable before activating it.
