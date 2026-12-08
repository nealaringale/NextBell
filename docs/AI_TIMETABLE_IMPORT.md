# NextBell AI timetable import

This feature lets a student upload a PDF or image of their own college timetable, extract a structured schedule with Gemini, review and correct the entries, then activate it as their personal NextBell timetable.

## How it works

1. The student selects a PDF, JPG, PNG or WEBP file.
2. NextBell asks for the student's division and practical/lab batch so parallel groups can be distinguished.
3. The selected document and prompt are sent to Gemini through Firebase AI Logic.
4. Gemini returns schema-constrained JSON containing day, start/end time, subject, faculty, room, batch, entry type and confidence.
5. NextBell validates the returned fields, flags schedule overlaps, and shows an editable preview.
6. The student approves the preview. The approved schedule is stored locally in the app's private preferences.
7. Home, Week, attendance course lists, class reminders, live status and the Android home-screen widget read from the same timetable repository.

The original PDF/image is not persisted by this feature. Timetable extraction is a cloud AI request, not on-device inference. The student's document is sent to Google's Gemini service through Firebase AI Logic. The schedule is stored on the device after approval and is included in NextBell's existing user-directed JSON backup.

## AI model

Primary model: `gemini-4-carbon` via Firebase AI Logic.

Gemini 4 Carbon supports multimodal PDF/image input and schema-constrained JSON output. It is the primary choice for complex timetable tables, merged cells and batch relationships. **Gemini 4 Carbon requires billing to be enabled for the selected Gemini API provider.** Review current model pricing, quotas and provider requirements before enabling this feature for real users.

Firebase AI Logic's current request-size ceiling is 20 MB. NextBell applies a lower app-side file limit to leave room for the prompt and encoded file. PDF uploads are limited to 12 MB and image uploads to 5 MB in the current build.

The model is not treated as the final authority. NextBell validates day/time/subject fields, displays overlap warnings and requires the student to review the extracted timetable before it becomes active. Missing or ambiguous source information must be corrected by the student; AI must not be relied on to infer it.

## Firebase setup

The repository intentionally ignores `android/app/google-services.json`. Do not commit project-specific Firebase configuration or App Check debug tokens.

1. Open the Firebase project used for NextBell, or create one.
2. Add an Android app with package name `com.nealaringale.nextbell`.
3. Download the matching `google-services.json` and place it at `android/app/google-services.json` on the local development machine.
4. In Firebase Console, open **AI Services → AI Logic** and complete its setup workflow.
5. Choose the Gemini Developer API for quick experimentation, or the Agent Platform Gemini API if you prefer that provider and have configured its billing requirements.
6. Enable the required Gemini model and billing/quota for `gemini-4-carbon`.
7. Keep Firebase App Check enabled for Firebase AI Logic.

### Local debug builds

Debug builds use the Firebase App Check debug provider. Run the app on a development device, find the generated debug token in Logcat, then register that token in Firebase Console → App Check → Apps → Manage debug tokens.

Keep that token private. Never commit it to GitHub and never use a debug provider or debug token in a production build.

Release builds use Play Integrity App Check. Register the app and configure Play Integrity in the Play Console/Firebase Console before relying on AI timetable import in a production release.

### GitHub Actions

The Android workflow runs on pushes to the `hackathon` branch. To allow Firebase-backed debug builds in CI, add a repository Actions secret named `NEXTBELL_GOOGLE_SERVICES_JSON_BASE64` containing the base64-encoded contents of the matching `google-services.json`.

The workflow can still compile without that secret, but Firebase AI Logic won't have a configured default Firebase app at runtime. Do not add the raw JSON file or private debug token to the repository.

## Current implementation boundaries

- Upload inputs: PDF, JPG, PNG and WEBP.
- The import screen asks for division and an optional practical/lab batch.
- The preview allows editing day, start/end, subject, teacher and room; long-press removes an entry.
- The current schema stores one weekly recurring timetable. Academic year and semester are retained as metadata.
- The imported timetable is local to that installation; use NextBell's JSON backup to move it to another device.
- Date-specific cancellations, rotating week-A/week-B schedules, exam timetables, multi-campus calendars, automatic timetable change detection and cross-device sync of the custom timetable are not included yet.
- AI extraction quality must be measured against real timetables from different colleges, languages, image quality and table layouts before broad release.
