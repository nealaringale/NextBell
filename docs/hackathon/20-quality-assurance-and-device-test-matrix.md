# 20 — Quality Assurance and Physical-Device Test Matrix

## 1. Objective

A green Gradle/Vite build does not prove Android alarms, notification access, ML Kit extraction, widgets, accessibility or browser storage work on real hardware. This matrix turns the important user journeys into repeatable acceptance tests.

Use synthetic profiles, schedules and financial notifications. Do not include real bank previews or identifiable student records in public evidence.

## 2. Test layers

| Layer | What it verifies | Evidence |
|---|---|---|
| Pure unit tests | Parser rules, routing, calculations and key validation | JUnit output |
| Android compile/lint | Java/resources/manifest/build compatibility and static checks | Gradle CI |
| Browser production build | JSX/module/dependency and static asset build | npm CI |
| Android UI/device QA | Permissions, lifecycle, notification delivery, OCR and UX | Physical device/emulator |
| Browser runtime QA | Responsive interactions, storage, service worker, keyboard and screen reader | Browser/device |
| Release/config QA | Firebase App Check, signing, Pages public access and artifact provenance | Console, Actions, incognito browser |

## 3. Android device matrix

### A. First launch and profile

| ID | Setup | Action | Expected result | Evidence |
|---|---|---|---|---|
| A-01 | Fresh install, cleared app data | Launch Student app | Profile/setup flow appears without crash | Recording, device/API |
| A-02 | Fresh install, deny notification permission | Continue setup | Core timetable and student records remain usable | Permission result |
| A-03 | Existing profile | Force-stop/relaunch | Profile and data persist | Before/after |
| A-04 | Upgrade install, matching signer | Install newer APK over existing | App updates without losing local data | APK hash/version |

### B. Timetable and OCR

| ID | Setup | Action | Expected result | Evidence |
|---|---|---|---|---|
| T-01 | NMIET profile and supported division/roll | Open day/week view | Applicable built-in sessions display | Profile and timetable |
| T-02 | DYPIT profile and group | Open timetable | Correct division/group routing | Profile and timetable |
| T-03 | Clear printed PDF | Import through document picker | Local extraction preview appears | Fixture and preview |
| T-04 | Clear straight JPG/PNG/WEBP | Import | Preview and editable schedule appear | Fixture/result |
| T-05 | Merged cells/parallel batches | Import and choose group | Correct lane split or safe rejection | Input and warning |
| T-06 | Skewed/faint/handwritten input | Import | Error/correction path; no silent activation | Failure/recovery |
| T-07 | Preview verification unchecked | Attempt activation | Activation remains disabled | Short recording |
| T-08 | Correct and confirm preview | Visit Home, Week, Attendance, reminders and widget | Consumers use the approved schedule | Cross-screen recording |

### C. Attendance, planner and reminders

| ID | Setup | Action | Expected result | Evidence |
|---|---|---|---|---|
| P-01 | Active timetable | Mark session present/absent | Summary and target recalculate | Before/after |
| P-02 | Repeat same attendance action | Reopen attendance | Duplicate meeting does not inflate totals | Test data |
| P-03 | Task due tomorrow | Save item | Item persists and reminder is scheduled | Planner/alarm |
| P-04 | Complete task before due | Wait for reminder time | Completed item is not notified as open work | State and notification |
| P-05 | Restart device | Allow boot receiver | Supported reminders are rescheduled | Device log |

### D. Money and notification boundary

| ID | Setup | Action | Expected result | Evidence |
|---|---|---|---|---|
| M-01 | No special access | Add manual expense/income | Ledger and summaries update | Screen |
| M-02 | Notification access enabled, app tracking off | Post supported alert | No automatic expense is added | Recording and ledger |
| M-03 | OS access and app opt-in on | Post synthetic alert from exact allowlisted package | Valid alert may create one derived record | Sanitised fixture |
| M-04 | Repeat identical event | Post again | Duplicate detector prevents second entry | Ledger comparison |
| M-05 | Financial-looking alert from unsupported package | Trigger callback | Source is rejected before text extraction | Test/log evidence |
| M-06 | Non-financial alert from supported package | Trigger callback | Content heuristic/parser rejects it | Sanitised event |
| M-07 | Revoke Android notification access | Post new alert | No processing occurs | Settings and ledger |
| M-08 | Disable app tracking, keep OS access | Post new alert | No processing occurs | App state and ledger |
| M-09 | Reconnect with old active notification present | Connect service | Old notification is not backfilled | Before/after |
| M-10 | Simulate burst above queue capacity | Deliver many eligible callbacks rapidly | Process stays responsive; bounded queue/drop diagnostic works | Performance/log |
| M-11 | Inspect preferences and Logcat | Search for unique synthetic preview phrase | Raw phrase is absent | Redacted inspection |

### E. Backup and restore

| ID | Setup | Action | Expected result | Evidence |
|---|---|---|---|---|
| B-01 | Profile with synthetic data | Export backup | Versioned JSON saved to user location | Sanitised structure |
| B-02 | Fresh test profile | Restore backup | Portable records overlay matching keys | Before/after |
| B-03 | Backup includes legacy SMS consent key | Restore | Legacy consent ignored; tracking remains off | Crafted JSON |
| B-04 | Backup includes current tracking key = true | Restore | Protected key skipped; tracking remains off | Crafted JSON |
| B-05 | Malformed/unknown schema | Restore | Clear error; current data unchanged | Error/state |
| B-06 | File larger than 1 MiB | Restore | File rejected | Error |
| B-07 | Malformed key/value type | Restore | Import fails without partial preference application | Before/after |

### F. Study Coach and Firebase

| ID | Setup | Action | Expected result | Evidence |
|---|---|---|---|---|
| AI-01 | Firebase absent | Open Study Coach | Clear unavailable/configuration message; local features work | Screen |
| AI-02 | Firebase configured, consent unchecked | Try request | No network request sent | Redacted traffic/log |
| AI-03 | Configured, consent checked | Submit academic topic | Gemini response appears | Redacted request/response |
| AI-04 | Enter obvious personal identifier | Submit | Best-effort input policy blocks it | Screen |
| AI-05 | App Check enforced | Make release-like request | Valid attestation succeeds; invalid token rejected | Firebase metrics |
| AI-06 | Exhaust local request cap | Submit more requests | Courtesy limit shown | Screen |
| AI-07 | Clear app data | Re-test local cap | Demonstrate that client cap resets; never describe it as server quota | Test note |

## 4. Browser QA matrix

| ID | Area | Action | Expected result |
|---|---|---|---|
| W-01 | First load | Open Vite app | UI renders without fatal console error |
| W-02 | Navigation | Visit main sections | Active navigation/state remain coherent |
| W-03 | Persistence | Add sample data and reload | Data remains in same browser profile when storage works |
| W-04 | Storage disabled | Block localStorage | App does not crash; failed writes are not described as saved |
| W-05 | Offline shell | Load once then disconnect | Static shell reopens if service worker installed |
| W-06 | Pages base path | Open public repository URL | Assets resolve below /NextBell/ |
| W-07 | Keyboard | Use Tab/Shift+Tab/Enter/Space | Controls reachable, focused and operable |
| W-08 | Screen reader | Use TalkBack/NVDA/VoiceOver | Names, states and heading order are meaningful |
| W-09 | Text size | Zoom to 200% | Primary actions remain usable |
| W-10 | Contrast | Measure text, controls and focus | WCAG AA targets are met |
| W-11 | Touch | Use narrow mobile viewport | Controls do not overlap and are usable |
| W-12 | Forced colours/reduced motion | Enable system preferences | Focus and state remain perceivable |

## 5. Accessibility acceptance targets

Use WCAG 2.2 AA as the browser target and validate native Android semantics with TalkBack.

- Every actionable control has an accessible name.
- Keyboard focus remains visible.
- Keyboard users can skip repeated navigation and reach the main content.
- Colour is not the only way to communicate state.
- Text/control contrast is measured.
- At 200% zoom primary actions remain available.
- Focus is not hidden by sticky/fixed UI.
- Non-essential motion respects user preferences.
- Native controls have usable touch sizes; verify with Android Accessibility Scanner and TalkBack.
- Test portrait and landscape where the feature supports it.

Current CSS has a skip link, focus styling, forced-colour support and increased touch targets. These are code improvements, not proof that a complete accessibility audit passed.

## 6. Performance and stability evidence

Record:
- cold-start time and device/API;
- timetable import duration, page count and input resolution;
- peak memory during PDF rasterisation/OCR;
- notification burst size, queue delay and rejected count;
- app size and APK/AAB SHA-256;
- repeated navigation without duplicate listeners/leaked activities;
- browser Lighthouse/axe result for deployed app.

Do not publish numerical performance claims until repeatable measurements exist.

## 7. Test report template

| Field | Value |
|---|---|
| Test ID | |
| Git commit | |
| Artifact name + SHA-256 | |
| Device/model | |
| Android/API or browser version | |
| Fixture ID | |
| Steps performed | |
| Expected outcome | |
| Actual outcome | |
| Pass/fail/blocked | |
| Log/screenshot | |
| Defect reference | |
| Retest commit | |

Do not commit real profile data, live bank previews or private backup files into the public test corpus.
