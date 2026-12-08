# 17 — Security Threat Model and Control Register

> Status: engineering threat model for the current hackathon branch. This is not a penetration-test report, security certification or legal opinion. Items marked for verification require evidence from a real device, Firebase project or deployment environment.

## 1. Security objectives

NextBell holds information that can reveal a student's identity, routine, academic progress and spending. The security objectives are:

1. **Confidentiality:** avoid unnecessary exposure of profiles, timetables, attendance, tasks, expenses, notification previews, backups and credentials.
2. **Integrity:** reject malformed imports, prevent duplicate ledger entries, keep timetable activation behind review, and avoid destructive restore behaviour.
3. **Availability:** keep core student workflows usable offline and bound background work so bursts cannot exhaust memory.
4. **User agency:** make sensitive features opt-in, disclose the data path, and provide a clear disable/revoke path.
5. **Evidence:** make security claims traceable to code, tests, CI logs and device checks.

## 2. Assets and trust boundaries

| Asset | Sensitivity | Current location | Primary boundary |
|---|---|---|---|
| Student profile | Personal | Android private preferences; browser localStorage | Local device/browser profile |
| Timetable and campus routine | Personal/behavioural | Android custom schedule store; browser state | Local store and selected file URI |
| Attendance | Academic | Android attendance store; browser state | Local storage |
| Planner items | Personal/academic | Android planner store; browser state | Local storage and alarm receiver |
| Expense ledger | Financial | Android expense store; browser state | Local storage |
| Notification preview | Potentially financial/private | Android listener process memory | Android notification-listener grant |
| Derived transaction | Financial | Android expense store | Local store and student review |
| Exported JSON backup | High: combines several datasets | User-selected file provider/location | Outside app-private storage |
| Study Coach topic | User-submitted content | Activity memory and Google AI service | Per-request consent, Firebase AI Logic and App Check |
| Firebase/Play signing secrets | Critical | Firebase Console and GitHub Actions secrets | Secret manager and release pipeline |
| Browser session data | Personal | Browser origin storage | Same-origin browser context |

### Trust boundaries

- **Android app sandbox:** app-private preferences and internal files.
- **Document provider:** selected timetable and backup files may be untrusted external input.
- **Notification listener:** Android may deliver previews from multiple apps after broad system access is granted.
- **Google AI:** Study Coach topics are sent externally after per-request consent.
- **Browser:** localStorage is readable by scripts running in the same origin; it is not an encrypted vault.
- **CI:** Actions workflows process source, configuration and signing secrets.
- **Public submission:** repository and static deployment must contain no credentials or private student data.

## 3. Threat sources

| Source | Capability or failure | Relevant surface |
|---|---|---|
| Malformed backup | Supplies crafted JSON, arbitrary preference keys or oversized content | Backup reader/restore |
| Untrusted document | Supplies corrupt/large/misleading PDF or image | Timetable import |
| Unrelated notification | Emits content that resembles a payment alert | Listener/parser |
| Curious device user | Reads local data or exported backup | Shared device, localStorage, backup |
| Compromised browser script/dependency | Reads browser-local data in the origin | React app and npm dependencies |
| Exposed developer credential | Uses Firebase, signing or GitHub permissions | Repository and CI |
| High event volume | Creates a notification burst | Listener callback/worker |
| Incorrect extraction/model answer | Produces false transaction or study advice | Parser and AI path |
| Configuration drift | App Check or Pages environment is not enforced/configured | Firebase Console/GitHub Pages |

## 4. Attack scenarios and controls

| ID | Scenario | Current source control | Residual risk / evidence required |
|---|---|---|---|
| T-01 | Backup overwrites runtime permission/consent state | Versioned schema; size/count bounds; key/type checks; protected-key filter; tracking forced off | Fuzz malformed JSON and test historical exports |
| T-02 | Restore clears unrelated local settings | Restore overlays portable keys; it does not clear the entire preference file | Verify merge semantics using two test profiles |
| T-03 | Backup re-enables payment tracking | Protected consent keys skipped; legacy opt-in removed; new flag set false | Test crafted JSON containing both consent keys |
| T-04 | Listener processes all notification sources | Exact package allowlist, financial-content heuristic, in-app opt-in and Android access checks | Validate supported app IDs on real devices; OS grant remains broad |
| T-05 | Listener silently backfills old active notifications | Listener no longer calls getActiveNotifications; only new posts are considered | Verify reconnect does not backfill |
| T-06 | Notification storm grows memory indefinitely | Single-thread worker with fixed queue of 64 and rejection handling | Measure queue delay and dropped count on device |
| T-07 | Raw notification text leaks into storage/logs | Bounded in-memory parsing; only derived fields and fixed diagnostics persist | Inspect preferences, Logcat, crash reports and backups with synthetic alerts |
| T-08 | Duplicate callback adds duplicate expense | Parser fingerprint and ExpenseStore.insertIfAbsent | Test repeated and near-duplicate fixtures |
| T-09 | False alert becomes a payment | Exact source allowlist, amount/context heuristic, parser validation and user review | Measure false positives/negatives on a redacted fixture set |
| T-10 | OCR silently activates wrong schedule | Local parsing, warnings, editable preview and explicit confirmation | Test merged, skewed, parallel-batch and Devanagari fixtures |
| T-11 | Study Coach sends topic without consent | Per-request notice and consent action | Test cancellation/back navigation; verify no request is sent |
| T-12 | AI usage cap is bypassed | Local five/day courtesy counter and App Check integration | Local counter resets when app data is cleared; server quota needed |
| T-13 | Debug App Check token enters release | Debug provider in debug source set; Play Integrity in release source set | Verify merged release dependencies and Firebase enforcement |
| T-14 | Signing/Firebase secret is committed | Git ignore patterns and CI secrets | Scan current tree/history/logs; rotate exposed credentials |
| T-15 | Browser storage exposed through same-origin script | Local-only architecture and safe storage wrappers | localStorage is not encrypted; XSS/dependency compromise remains |
| T-16 | Workflow gets excessive permissions | Read-only contents for build jobs; Pages permissions scoped to deploy jobs | Review each workflow trigger, action source and environment rule |
| T-17 | Release artifact is signed with temporary key | Gradle refuses release AAB/APK when stable signing material is absent | Validate release signing in isolated CI |

## 5. Security invariants

These rules must survive future refactors:

- Core timetable, attendance, planner and manual money flows remain useful offline.
- Do not reintroduce SMS read/receive permissions or an SMS receiver without separate product and policy review.
- Automatic payment detection requires both Android notification-listener access and explicit in-app enablement.
- Only exact allowlisted package identifiers may reach notification text extraction.
- Do not use active-notification history as an implicit import.
- Never persist or log raw notification title/body. Persist only necessary derived fields and bounded operational metadata.
- Keep the notification worker queue bounded.
- Store money in integer paise.
- Treat OCR as untrusted extraction; never activate an unreviewed schedule.
- Backups are data snapshots, not permission/consent snapshots.
- Do not store AI prompts/responses without a separate retention design and explicit disclosure.
- Never commit Firebase config, App Check debug tokens, upload keystores, credentials or real student data.

## 6. Verification procedure

### Automated
- [ ] Android unit tests pass.
- [ ] Android lint passes.
- [ ] Browser production build passes.
- [ ] Backup tests reject malformed/protected values and accept portable keys.
- [ ] Notification allowlist tests reject generic apps and unknown packages.
- [ ] Payload-bound tests reject empty and oversized text.
- [ ] Repository scan finds no SMS permission/receiver or credential files.

### Physical device
- [ ] Clean install does not request sensitive access at first launch.
- [ ] Grant notification access but leave app tracking off; confirm no expense is added.
- [ ] Enable tracking; validate a supported new payment alert.
- [ ] Post non-financial content from supported source; confirm it is ignored.
- [ ] Post financial-looking content from unsupported package; confirm it is ignored.
- [ ] Revoke OS access; confirm processing stops.
- [ ] Disable tracking in-app; confirm processing stops.
- [ ] Reconnect listener; confirm old active alerts are not imported.
- [ ] Simulate burst; confirm responsiveness and bounded queue.
- [ ] Search local stores and Logcat for a unique synthetic preview phrase; confirm raw content is absent.
- [ ] Restore crafted backup; confirm tracking stays off and unrelated preferences remain.
- [ ] Check Study Coach before/after consent and with App Check enforcement enabled.
- [ ] Inspect release APK/AAB permissions and dependency graph.

## 7. Residual risk

NextBell has not been independently penetration-tested. Android notification access is broad and cannot be narrowed by the app to a single field or bank. The parser is heuristic, the local AI counter is bypassable by clearing app data, browser localStorage is not encrypted, and exported backups are readable JSON. Keep these limitations in privacy and release documentation.

See [07 — Data Protection, Privacy and Security](07-data-protection-and-privacy.md) and [09 — Testing and Validation](09-testing-and-validation.md).
