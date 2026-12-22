# Gemini timetable scanning and activation

NextBell can import a timetable from an original PDF or photo, reconstruct the schedule with Gemini, let the student review and correct the result, and activate the imported timetable across the app.

## Student workflow

1. During onboarding, choose **Upload or scan timetable**, or later open **Settings → AI Timetable Scanning**.
2. Optional: tap **Check Gemini connection** first. This sends a small text-only test through the same Firebase AI Logic and App Check path as a real scan, without a student API key or reserving a timetable-scan quota slot.
3. Choose **Scan with camera** to use ML Kit's document capture, page correction and multipage PDF output, or choose an existing PDF/photo/CSV/TXT file.
4. For camera-captured pages and directly imported photos, ML Kit Text Recognition runs locally and supplies line text with bounding-box coordinates. Gemini still receives the original visual PDF/image and must verify the OCR hints against the actual grid. CSV/TXT/TSV use the deterministic local parser.
5. Check the detected institution, programme, term, weekdays, times, subjects, codes, faculty, rooms, groups, practical rotations and printed roll/PRN ranges.
6. Correct any unclear rows in the review screen. Rows that could not be parsed are counted and explained rather than silently discarded. Choose the student's group or enter the roll/PRN when the timetable contains explicit identifier ranges.
7. Select **Use this timetable** to activate the reviewed schedule. The current schedule is not replaced while the scan is running or while the student is reviewing it.
8. The imported timetable is then used by Home, Week, class reminders, live class notifications and the Android home-screen widget. The Home and College screens show the detected institution, programme, term and imported subjects instead of a generic built-in college profile.
9. Open the same screen to edit/add classes, replace the import, reactivate the saved import, or switch back to the previous built-in college timetable. Switching back does not delete the imported timetable.

## Extraction behavior

- PDF and image files are sent as multimodal input through Firebase AI Logic. The app does not flatten a document into OCR text before asking Gemini to interpret its layout.
- Large phone photos are automatically downsampled and JPEG-compressed to stay below Gemini's per-image inline-data limit. PDFs up to 12 MiB are sent as PDFs; larger PDFs are rendered into compressed page images (up to 8 pages) so the total request stays below the Gemini Developer API request-size limit.
- The prompt directs Gemini to inspect all pages, weekday columns, time rows, merged cells, course legends, faculty labels, room labels and subgroup information.
- An occupied cell spanning multiple time rows should become one event with the full start/end time.
- Parallel practical groups are split only when the printed course, group and room lists are clearly aligned and contain the same number of items.
- Roll/PRN ranges are copied only when the source timetable explicitly prints both endpoints. NextBell does not infer a student's batch from an absent or ambiguous range.
- The result is constrained to JSON and independently validated by the Android app.
- Each detected row carries a `HIGH`, `MEDIUM` or `LOW` confidence hint and extraction notes. Confidence is a review aid, not a probability or guarantee; rows with notes or lower confidence are explicitly flagged for the student to check.
- Time parsing accepts common printed notations such as `9 AM`, `09:30AM`, `1.30 p.m.`, `930` and `1430`, as well as 24-hour `HH:mm` values.
- The import/review UI follows the six existing NextBell color palettes (Midnight, Tide, Petal, Grove, Amber and Porcelain), including text, cards, controls and status-bar colors.
- Repeated model detections are deduplicated. Overlapping sessions for the same audience are rejected before activation; parallel sessions for distinct groups are allowed.
- Recurrence supports `WEEKLY`, `WEEK_A`, `WEEK_B`, `FIRST_AND_THIRD_SATURDAY` and `SECOND_AND_FOURTH_SATURDAY`. Week A/B alternates every seven days from a student-confirmed Week A date. The app will not guess that anchor, and same-time Week A and Week B entries are treated as mutually exclusive. A weekly entry still conflicts with a Week A/B entry.
- CSV/TXT imports use the local parser and do not consume Gemini requests.
- Manual entry and edits are available after import. Saving a change refreshes class alarms, the live notification and the widget.

## Schedule storage and sync

- The imported timetable is stored in the app's `nextbell_profile` preferences using schema-versioned JSON.
- The previous built-in college selection is retained so the student can switch back without losing the custom schedule.
- The Week A Monday anchor is saved with the imported timetable and follows it through local backups and Firebase timetable sync.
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
- Maximum source file size enforced by the app: 50 MB. Inline images are compressed to 4 MiB or less; large PDFs are converted to page images with a 12 MiB combined media budget.
- CSV, TSV and TXT imports use the local deterministic parser.
- The application can compile without `google-services.json`, but live Gemini requests will report Firebase as unconfigured.
- The camera scanner dependency is `com.google.android.gms:play-services-mlkit-document-scanner:16.0.0`; it uses Google Play services and may need to download its scanner module on first use. The on-device OCR dependency is `com.google.android.gms:play-services-mlkit-text-recognition:19.0.2`.
- The camera scanner is limited to eight pages per capture to control memory and payload size. Large imported PDFs are also limited to eight pages when they must be rasterized for inline transfer. ML Kit OCR hints are capped; if OCR fails or the model is still downloading, the Gemini visual extraction still proceeds.
- GitHub Actions verifies compilation, unit tests, lint and APK packaging. Live inference still requires an enabled Firebase AI Logic backend, a correctly registered App Check provider/token, an internet connection and available model quota.
- A correct build does not prove that a particular institution's timetable was perfectly reconstructed. Verify the review against the original timetable before activating it.
