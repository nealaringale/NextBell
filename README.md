# NextBell

## Fully local timetable import (hackathon branch)

Students can import their own college timetable from a PDF, JPG, PNG or WEBP. Android uses bundled ML Kit OCR (Latin with Devanagari fallback), Android's local PDF renderer and an on-device grid parser. The file is not sent to a remote AI service. The editable preview requires student review before activation. Once approved, the custom schedule drives Home, Week, attendance subject lists, class reminders, live status and the home-screen widget through a shared timetable repository.

The companion web dashboard stores records in browser localStorage and caches its static app shell after the first visit for offline reopening. Android uses app-private storage. There is no Firebase account, cloud record storage, remote timetable inference or automatic cross-device sync. Use NextBell's JSON backup/export flow to move records manually. Setup, privacy and extraction limitations are documented in [local timetable import setup](docs/AI_TIMETABLE_IMPORT.md).


## NMIET First Year timetable source imports

The official FE Semester I source-sheet metadata received so far is catalogued in
[`docs/timetables/fe-2026-27-sem1-divisions-g-m.json`](docs/timetables/fe-2026-27-sem1-divisions-g-m.json).
This first import covers Divisions G, H, I, J, K, L and M (W.E.F. 16 September 2026,
Revision 00), including each sheet's class teacher, subject/faculty abbreviations,
and practical-batch roll ranges. Division B remains the existing app timetable.

The accompanying [human-readable sheet transcription](docs/timetables/fe-2026-27-sem1-divisions-g-m-transcription.md)
preserves the printed weekly cell labels for review.

The catalog is a source-data staging file, not yet the live timetable engine.
Before a new division is enabled for home schedules, attendance, widgets or alarms,
its weekly cells must be normalized into time-bounded events and checked against
the source sheet for batch overlap, tutorial/library roll splits, room and faculty.
Do not infer missing timetable details or enable reminders from an unverified import.

## NMIET First Year timetable source imports — second batch

A second set of official FE Semester I source sheets has been catalogued at
[`docs/timetables/fe-2026-27-sem1-divisions-a-b-n-o-p.json`](docs/timetables/fe-2026-27-sem1-divisions-a-b-n-o-p.json)
with a [human-readable transcription](docs/timetables/fe-2026-27-sem1-divisions-a-b-n-o-p-transcription.md).
This batch covers Divisions A, B, N, O and P (W.E.F. 16 September 2026, Revision 00).
Division B already exists in the Android implementation; its newly supplied official
sheet is for source comparison, not an automatic schedule replacement.

Together with the first batch, official-sheet metadata has now been staged for
Divisions A, B, G, H, I, J, K, L, M, N, O and P. These files remain source catalogues
and transcriptions, not the live timetable engine. New divisions must not be enabled
for student reminders, attendance, widgets or live schedules until every merged cell,
time slot, room, faculty abbreviation and batch audience is normalized and reviewed.

## NMIET First Year timetable source imports — third batch

The third batch of official FE Semester I sheets is catalogued in
[`docs/timetables/fe-2026-27-sem1-divisions-c-d-e.json`](docs/timetables/fe-2026-27-sem1-divisions-c-d-e.json)
with a [human-readable transcription](docs/timetables/fe-2026-27-sem1-divisions-c-d-e-transcription.md).
This batch covers Divisions C, D and E (W.E.F. 16 September 2026, Revision 00).

Official timetable source sheets have now been staged for Divisions A, B, C, D, E,
G, H, I, J, K, L, M, N, O and P. Division F is the only A–P sheet still outstanding.
Division B's newly supplied official sheet is a source-validation copy and must be
compared against its existing Android timetable before any replacement.

These files remain source catalogues/transcriptions, not the live timetable engine.
Every merged cell must be normalized to its exact time interval and audience before
new divisions are enabled for schedules, attendance, widgets or notifications.

## NMIET First Year timetable source imports — final A–P division

The final missing official FE Semester I sheet, Division F, has been catalogued in
[`docs/timetables/fe-2026-27-sem1-division-f.json`](docs/timetables/fe-2026-27-sem1-division-f.json)
with its [human-readable transcription](docs/timetables/fe-2026-27-sem1-division-f-transcription.md).
This sheet is W.E.F. 16 September 2026, Revision 00, and records F-1 (rolls 1–25),
F-2 (26–50), and F-3 (51 onwards).

Official source sheets are now staged for all 16 First Year divisions A–P. This is
completion of source collection, not activation in the Android timetable engine.
Division B remains the existing bundled Android schedule pending source reconciliation;
the other divisions still require exact slot-boundary normalization, review and tests
before their schedules can drive Home, Week, Attendance, notifications or widgets.

## D. Y. Patil Institute of Technology, Pimpri — First Year timetable

The Play Store branch includes a college-specific timetable extracted from the user-supplied
**Master Time Table Academic Year 2026–27, Semester I, effective 05-10-2026** for
Dr. D. Y. Patil Institute of Technology, Pimpri, Pune. The five-page source covers
Monday to Friday and divisions A–T. The Android data file
`DyPatilTimetableData.java` contains 600 source-derived class/practical entries.

The timetable's six class periods are 09:00–10:00, 10:00–11:00, 11:30–12:30,
12:30–13:30, 14:30–15:30 and 15:30–16:30, with the printed 11:00–11:30 short break
and 13:30–14:30 lunch break inserted between periods. Faculty labels and room/wing
details are shown only to the extent they are printed in the source; faculty
abbreviations are not expanded into guessed names.

**Practical groups:** the master timetable prints two groups per division (A1/A2
through T1/T2) but does not contain roll-number ranges for those groups. DYP students
must therefore choose the group printed on their own batch notice. NextBell does not
infer a DYP subgroup from roll number.

**Source-label notes:** the Friday Division I row contains a subgroup label printed as
`S2`; it is interpreted as `I2` because it appears in the Division I row. The Friday
Division T row contains `J1/J2`; these are interpreted as `T1/T2` for the same reason.
These are row-context normalizations, not confirmation of corrected source labels.
They are documented in `DyPatilTimetableData.java` and should be checked if the
institute issues a corrected timetable.

The college selector is shown during first-run profile setup. Existing profiles retain
their college; a student can switch college, division and (for DYP) practical group
from Settings → Profile. The bottom navigation contains no College tab. College-specific
routing is shared by Home, Week, attendance course lists, reminders, live status,
the home-screen widget. Profile and timetable information stays on-device.

## Product and data model

- **Android app:** Java, Android SDK 36 (Android 16), minimum Android 8.0 (API 26), target SDK 36. Screens are native views hosted in `MainActivity`; timetable, attendance, planner, finance, notification, SMS parsing, and backup logic live in Java classes.
- **Timetable:** NMIET First Year Engineering, Semester I supports divisions A–P and derives practical batches from the published roll ranges. Dr. D. Y. Patil Institute of Technology, Pimpri, First Year Engineering, Semester I supports divisions A–T and requires an explicit A1/A2-style practical-group choice because the supplied master timetable has no roll ranges. Both schedules are bundled and available offline. Existing installations with a missing or legacy college identifier migrate to NMIET.
- **Study planning:** attendance marks, assignment/exam/task items, and due dates are stored locally. Bunk estimates use only sessions the student has recorded. Deadline reminders are approximate Android alarms and require notifications to be enabled.
- **Profile, study data, and money:** stored locally in the app's private `SharedPreferences`. The selected college, division, roll number and DYP practical group are included in local JSON backups. Android system cloud backup and device-to-device transfer are excluded. The user can export a readable JSON backup to a file they choose. Anyone who receives that file can read it.
- **Money entry:** direct SMS ingestion is the primary bank-alert path after the user explicitly enables RECEIVE_SMS. Notification access remains an additional fallback for UPI/wallet alerts. Raw message text is not saved or uploaded; only parsed transaction fields and duplicate fingerprints are retained locally. Google Play lists SMS-based money management (including budgeting apps) as an eligible SMS-permission use case, subject to the Play Console declaration and review/approval. Keep the prominent disclosure, consent, privacy policy and Data safety answers aligned with the actual on-device processing.
- **Private debug install (Windows):** enable USB debugging, connect the phone, extract the student APK, then run `adb install -r NextBell-student-debug.apk` from the folder containing the APK. ADB's shell package installer allowlists restricted permissions by default unless told to restrict them; this does not itself grant runtime permissions. Open NextBell → Money → Manage → Enable SMS tracking and grant the Android prompt.
- **realme/ColorOS background settings:** allow NextBell background activity/auto-launch and remove battery restrictions when available. OEM power controls can stop background listener services even while Notification access still appears granted.
- **Distribution note:** notification access is highly sensitive and must be transparently disclosed and used only for the user's requested transaction tracking. The app retains its opt-in SMS ingestion and inbox-import features; Google Play lists SMS-based money management as a possible exception, but it requires the feature to be core, there must be no alternative, and approval is not automatic; see the release checklist in [.github/PLAY_STORE_RELEASE.md](.github/PLAY_STORE_RELEASE.md). See the release checklist in [.github/PLAY_STORE_RELEASE.md](.github/PLAY_STORE_RELEASE.md).
- **Play Store resources:** [privacy policy](https://nealaringale.github.io/NextBell/privacy-policy.html) and [account/data deletion request](https://nealaringale.github.io/NextBell/delete-account.html) are published from `public/` by the GitHub Pages deployment. Verify both live URLs after merging to `main` before entering them in Play Console. See [Google Play's SMS permission policy](https://support.google.com/googleplay/android-developer/answer/10208820) and [Android's hard-restricted permission documentation](https://source.android.com/docs/core/permissions/runtime_perms).
- **Admin companion:** a separate local draft tool. It does not publish timetable changes to student devices.
- **Browser prototype:** `src/` is an older Vite demo with fixture data; it is not the Android app or the download website and should not be treated as the live timetable source.



**Play Store release baseline:** branch `playstore`, version `0.7.0`. Build artifacts must be produced from the current branch head after the final profile, payment-settings and timetable validation changes.

## Multi-college Android profile and timetable routing

The first-run setup asks students to choose NMIET or D. Y. Patil, then displays only
the selected institution's supported divisions. DYP students also choose the practical
group printed on their batch notice. Existing student profiles keep their saved college.
College, division and practical group changes are available from Settings → Profile;
the bottom navigation has no College tab.

The selected profile drives Home, Week, attendance courses, class reminders, live
status, the home-screen widget. Profile and timetable information stays on-device. NMIET practical
batches continue to be derived from the original roll ranges; divisions J, K, L, M
and P reject rolls above 74 as their published sheets specify. DYP practical groups
are explicit, not roll-derived. Changing DYP groups also isolates their attendance
records. Division B continues to delegate to the original `TimetableData` schedule.

Existing installations without a division preference are migrated to Division B,
and installations without a college identifier are migrated to NMIET. The Android
JSON backup includes all local preferences; there is no account-based sync.
college, division, roll number and practical group.

**Verification:** `FirstYearTimetableDataTest`, `CollegeTimetableDataTest` and
`DyPatilTimetableDataTest` cover NMIET batch boundaries, DYP divisions and groups,
representative source cells, shared classes, breaks, attendance routing and Division B
regression equivalence. GitHub Actions is configured to run the Android workflow on
pushes to the `playstore` release line as well as existing development/release branches.

## Build and verify Android

Install JDK 17, Android SDK Platforms 35 and 36, Android Build Tools 36.0.0, and Gradle 8.13. The student app targets API 36; the private Admin companion still compiles against API 35. From `android/`, run:

```sh
gradle --no-daemon :app:testDebugUnitTest :app:lintDebug assembleDebug
```

The student APK is written to:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions runs Android unit tests, lint, and both debug APK builds on pushes to `main` / `feature/announcements` and on pull requests to `main`. It uploads separate student and Admin debug APK artifacts. Run the same workflow manually (or push a `nextbell-v*` tag) to build a signed student Play Store AAB. See [.github/PLAY_STORE_RELEASE.md](.github/PLAY_STORE_RELEASE.md). The website and privacy-policy page are deployed separately by the Pages workflow when changes reach `main`.

### Stable signing for Android updates

The student app's Play Store AAB must be signed with a persistent upload keystore. Configure these four repository Actions secrets: `NEXTBELL_KEYSTORE_BASE64`, `NEXTBELL_KEYSTORE_PASSWORD`, `NEXTBELL_KEY_ALIAS`, and `NEXTBELL_KEY_PASSWORD`. The release job fails rather than producing an unsigned Play bundle when they are missing. Debug CI may still use its temporary key. See [.github/STABLE_SIGNING_SETUP.md](.github/STABLE_SIGNING_SETUP.md).

## Build the browser prototype

With Node.js installed, run:

```sh
npm install
npm run build
```

## Install on a connected Android device

After enabling USB debugging and accepting the device's computer prompt, check the serial with `adb devices -l`. Install an update with:

```sh
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

Android only accepts an in-place update when the app ID and signing certificate match. If installation reports a signature conflict, first export the profile and spending from **Settings → Backup & Restore**. Reinstalling by removing the old app can erase its local data.

