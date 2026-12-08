# 22 — Architecture Decision Records

This log records decisions shaping the current hackathon implementation. An ADR explains the reasoning and trade-offs; it does not prevent future decisions from changing.

## ADR-001 — Local-first student workspace

**Status:** Accepted

**Context:** Students need timetable, attendance, planning and money tools when network or institution APIs are unavailable.

**Decision:** Core Student data remains app-private and timetable sources are bundled. There is no account, central student database or automatic cross-device sync.

**Consequences:** Core features work offline; multi-device sync and central Admin broadcast are unavailable; user-directed JSON backup needs careful handling; browser and Android records are separate. Any future sync requires authentication, authorisation, encryption, retention and migration design.

## ADR-002 — One canonical timetable repository

**Status:** Accepted

**Context:** Home, week view, reminders, attendance and widget must agree about the active schedule.

**Decision:** Route queries through TimetableRepository. An approved custom timetable takes precedence over bundled college schedule data.

**Consequences:** Consumers share one source; extraction requires validation and human review; new schedule sources must enter through the repository.

## ADR-003 — Local OCR and human confirmation

**Status:** Accepted

**Context:** Timetable documents contain personal schedule data and varied layouts. Remote OCR would add data transfer and connectivity requirements.

**Decision:** Use Android document selection, local PDF rasterisation, bundled ML Kit recognition and local parsing. Require editable preview and confirmation before activation.

**Consequences:** Import can work offline and the importer does not upload the selected timetable to a remote OCR service. Parsing remains fallible; no accuracy percentage is claimed without a labelled corpus. Review is part of the correctness model.

## ADR-004 — Manual ledger remains the baseline

**Status:** Accepted

**Context:** Automatic capture can help, but providers use variable alerts and students do not share a single app/bank.

**Decision:** Manual expense/income entry remains the dependable fallback. Notification capture is optional and best-effort.

**Consequences:** Missing formats do not block ledger use; imported entries need review; the product must not claim full bank integration or complete payment coverage.

## ADR-005 — Remove direct SMS permissions

**Status:** Accepted for hackathon branch

**Context:** Earlier code requested Android SMS read/receive permission and included SMS receiver/history import. NextBell's primary purpose is a student workspace, not an SMS/Phone/Assistant handler.

**Decision:** Remove READ_SMS, RECEIVE_SMS, SmsTransactionReceiver and inbox import from the current hackathon source. Retain only a payment-notification path requiring Android notification-listener access and separate in-app opt-in. Restrict candidate callbacks to exact supported bank/payment package IDs; do not backfill already active notifications; cap the background queue.

**Consequences:** Direct SMS inbox/history capture is no longer supported. Some payment apps may be unsupported; manual ledger remains. Notification-listener access is still broad and needs clear disclosure. Parser class retains legacy SMS-format fixtures, but those do not create an Android SMS access path.

## ADR-006 — Bounded backup and portable preference keys

**Status:** Accepted

**Context:** User-provided JSON is untrusted. Restoring arbitrary keys or calling clear() could overwrite runtime/consent state.

**Decision:** Use versioned JSON, file/count bounds, typed values, key validation, protected-key filtering and overlay restore. Ignore protected legacy keys during read; always set notification tracking off after restore.

**Consequences:** Old schema-v1 backups can retain valid student data while protected flags are skipped. Permissions and consent must be re-established. Future format changes need compatibility and no-partial-write tests.

## ADR-007 — Isolate optional AI Study Coach

**Status:** Accepted

**Context:** AI adds academic assistance but introduces network transfer, provider terms, quota and abuse risks.

**Decision:** Keep AI in a dedicated screen and route through Firebase AI Logic with per-request consent and App Check. Send only the entered topic and mode; do not automatically attach profile, timetable, attendance, planner or expense data.

**Consequences:** Core local workflows do not depend on Firebase. Local counter is a courtesy guard. App Check enforcement, terms, quotas and billing must be verified in target project.

## ADR-008 — Separate browser storage

**Status:** Accepted

**Context:** A functional web companion is required while Android is the fuller student-workflow surface.

**Decision:** Keep browser records in localStorage and static shell in service-worker cache. Do not imply automatic sync with Android.

**Consequences:** Browser app has local persistence but no feature parity/central sync. localStorage is not encrypted; same-origin scripts and shared browser profile are relevant risks.

## ADR-009 — Preserve source layout; organise documentation

**Status:** Accepted

**Context:** Moving files risks Gradle package paths, Vite entry points, manifest references, resources and CI paths.

**Decision:** Keep source in existing locations; consolidate submission documentation under docs/hackathon, plus root security/contribution guidance.

**Consequences:** No broad source migration is needed for documentation. Keep file map/index accurate. Refactor source in small tested stages.

## ADR-010 — Least-privilege CI and dependency review

**Status:** Accepted

**Context:** Build jobs need source read; only Pages deploy job needs deployment permissions.

**Decision:** Use read-only contents permission for build workflows, Pages upload/deploy permission for Pages workflow, current major action versions, npm ci, Gradle 8.13 and weekly Dependabot for npm, Gradle and GitHub Actions.

**Consequences:** Build jobs need no content-write permission. Pages still depends on repository configuration. Dependency PRs need human review and test runs. Pinning third-party actions to immutable commit SHAs remains a further hardening candidate.

## ADR-011 — Avoid speculative API additions

**Status:** Accepted

**Context:** More services add credentials, data flows, cost and maintenance burden without automatically improving student outcomes.

**Decision:** Do not add Firebase Auth, Firestore, FCM, Calendar or Maps solely to increase the technology count. Integrate only when an actual user journey requires it and its security/maintenance cost is justified.

**Consequences:** Current product remains smaller and offline-capable. Multi-device sync, institution integration, campus navigation and Admin broadcast remain roadmap items.

## ADR review rule

Revisit an ADR when code changes the decision, platform policy changes, a backend or sensitive permission is introduced, or user/device evidence invalidates the trade-off. Record migration impact rather than silently rewriting history.
