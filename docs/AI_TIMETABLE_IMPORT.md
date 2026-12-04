# AI timetable import

## Student experience

1. Open **Your timetable** and choose the original timetable PDF or a clear photograph.
2. NextBell sends the original file to Firebase AI Logic. It asks the model to read the grid, interpret merged cells, cross-reference the course-code/subject/faculty legend, and return a structured timetable draft.
3. The app validates the proposed weekday, times and class name, then displays a preview grouped by day.
4. If the timetable prints roll-number or PRN ranges for batches, the student enters that identifier once and NextBell matches it automatically (for example F1, F2 or F3). A manual group selector remains as a fallback when no range is printed.
5. Only after the student taps **Use this timetable** does the app replace the active timetable. A failed import or rejected draft leaves the existing timetable intact.

CSV and TXT imports continue to use the deterministic row parser. Export spreadsheets as CSV or PDF for now.

## Firebase project setup (required for AI imports)

The Android application can build without a Firebase configuration, but AI imports require a configured Firebase project.

1. Register the Android application ID `com.nealaringale.nextbell` in the Firebase project used by NextBell.
2. Enable **Firebase AI Logic** for that project and enable its Gemini Developer API backend.
3. Download that Android app's `google-services.json` and configure it in local development at `android/app/google-services.json`. Do not commit the file.
4. For GitHub Actions builds, encode the file as Base64 and store it as the repository Actions secret `NEXTBELL_GOOGLE_SERVICES_JSON_BASE64`. The existing Android workflow writes the secret to the expected local file during the CI job.
5. For a debug build, run NextBell and read the Firebase App Check debug token from Android Logcat. Register that exact debug token under Firebase App Check for the Android app. Do not commit or publish debug tokens.
6. For a release build, configure and verify the Play Integrity App Check provider for the published Android app and its signing certificate. The app initialises Debug App Check in debug builds and Play Integrity in release builds.

The app does not contain a Gemini API key. Firebase AI Logic provides the client-to-Firebase proxy and the model request. App Check must be configured for the actual Firebase app before an on-device inference test can succeed.

## Supported extraction rules

- Original PDF and image inputs are sent to the multimodal model; the app does not flatten the document to OCR text first.
- The prompt asks the model to reconstruct weekday columns, time rows, merged cells, course-code/subject/faculty legends, slash-aligned parallel practical rotations, and explicit roll/PRN-to-batch ranges.
- If a timetable cell lists equal-length slash-separated course, batch and room sequences, the model aligns them by position only when the printed list structure is unambiguous.
- PRN / roll ranges are saved with the timetable. NextBell compares the one-time student identifier against those inclusive ranges and selects the matching batch. A range that does not match is never guessed.
- Model output is constrained to a JSON response schema. The Android app still independently checks each proposed event.
- Timetable classes are stored as a draft and are only committed when the user activates the reviewed schedule.
- Supported Saturday recurrence values are `WEEKLY`, `FIRST_AND_THIRD_SATURDAY`, and `SECOND_AND_FOURTH_SATURDAY`.
- Group resolution remains part of the pending draft; it is not written to the active profile until the student accepts the timetable.
- Unclear room, faculty, or subgroup mappings must remain blank/combined rather than be guessed.

## Verification boundary

GitHub Actions verifies Java compilation, unit tests, lint and APK packaging. It does not prove that a particular institution's timetable has been reconstructed correctly by the live model. That requires the Firebase project setup above and a real-device import/review test using the college's original PDF or image.
