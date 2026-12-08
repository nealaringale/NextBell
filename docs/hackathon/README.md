# NextBell — Hackathon Documentation

This directory is the complete product, engineering, security, validation and submission documentation pack for the **Campus & Industries | Build Smarter Ecosystems** challenge.

**Chosen vertical:** Campus.

**Product thesis:** NextBell brings a student's repeating campus day into one usable workspace: timetable, attendance, planner, money and reminders. The native Android app is the richer product surface. The React/Vite browser companion is an interactive local dashboard for the website requirement; it has its own browser storage and is not in sync with Android.

## Read this first

| Order | Document | Why it matters |
|---:|---|---|
| 1 | [01 — Executive summary](01-executive-summary.md) | Product thesis, target user and current status |
| 2 | [02 — Problem and challenge alignment](02-problem-and-challenge-alignment.md) | Official prompt, selected campus problem and rubric traceability |
| 3 | [03 — Product scope and user journeys](03-product-scope-and-user-journeys.md) | Personas, scope, screens and core end-to-end journeys |
| 4 | [04 — Feature specification](04-feature-specification.md) | Observable behaviour and acceptance boundaries by feature |
| 5 | [05 — System architecture](05-system-architecture.md) | Application surfaces, data paths, boundaries and diagrams |
| 6 | [06 — Timetable import engineering](06-timetable-import-engineering.md) | Document intake, on-device OCR, grid parsing and limitations |
| 7 | [07 — Data protection and privacy](07-data-protection-and-privacy.md) | Data inventory, permissions, external transfers and backup |
| 8 | [08 — Web and Admin applications](08-web-and-admin-applications.md) | Browser dashboard and local-only Admin draft tool |
| 9 | [09 — Testing and validation](09-testing-and-validation.md) | Unit-test inventory, CI and validation gaps |
| 10 | [10 — Build, run and CI](10-build-run-and-ci.md) | Local setup, commands, workflows, secrets and deployment |
| 11 | [11 — Live demonstration script](11-live-demo-script.md) | Pre-flight, timed demo and recovery steps |
| 12 | [12 — Presentation notes](12-presentation-notes.md) | Pitch structure, speaker notes and judge questions |
| 13 | [13 — Limitations and roadmap](13-limitations-and-roadmap.md) | Honest constraints, priorities and acceptance evidence |
| 14 | [14 — Submission checklist](14-submission-checklist.md) | Exact challenge requirements and go/no-go status |
| 15 | [15 — Project file structure](15-project-file-structure.md) | Repository map and module responsibilities |
| 16 | [16 — Google services and AI Study Coach](16-google-services-and-ai-study-coach.md) | ML Kit, Firebase AI Logic, Gemini and App Check |
| 17 | [17 — Security threat model](17-security-threat-model.md) | Assets, attack scenarios, controls and residual risk |
| 18 | [18 — Data model and storage contracts](18-data-model-and-storage-contracts.md) | Persistence ownership, invariants and backup contract |
| 19 | [19 — Developer onboarding](19-developer-onboarding.md) | Environment setup, commands and contribution workflow |
| 20 | [20 — QA and device test matrix](20-quality-assurance-and-device-test-matrix.md) | Repeatable Android, browser and release acceptance tests |
| 21 | [21 — Release and submission runbook](21-release-and-submission-runbook.md) | Freeze, artifact identity, Pages, branch-count and attempt gates |
| 22 | [22 — Architecture decision records](22-architecture-decision-records.md) | Rationale and consequences of key engineering choices |
| 23 | [23 — Judging evidence map](23-judging-evidence-map.md) | Challenge rubric, demo evidence and metrics still to collect |

## How to use this pack

- **Judge or evaluator:** start with 01, 02, 03, 11, 12 and 23. Use 14 and 21 to see actual submission readiness.
- **Developer:** start with 05, 06, 18, 19 and 20.
- **Security reviewer:** start with 07, 17 and 18, then inspect the exact source and tests.
- **Release owner:** use 09, 10, 14 and 21. A workflow file alone is not evidence of a successful build or public deployment.

## Source-of-truth rules

1. **Implementation is authoritative.** If a document and the current hackathon source disagree, the source wins and the doc must be fixed.
2. **A build pass is not a feature-validation pass.** CI proves only the commands/tests it actually executes.
3. **No unsupported metrics.** No OCR accuracy, adoption, time-saving, performance or institution-deployment claim is made without measurement.
4. **Cloud boundary is explicit.** Core student data is local. Firebase AI Logic is used for the optional consent-based Study Coach. There is no Firebase Authentication, Firestore student-record sync, FCM student broadcast or Admin publishing backend.
5. **Notification boundary is explicit.** The current branch has no SMS read/receive permissions or SMS receiver. Automatic payment detection uses Android notification access, an in-app opt-in and exact package filtering; it remains best-effort.
6. **Prototype boundaries are explicit.** Browser and Android stores are separate and do not sync. The Admin app is a local draft tool.
7. **Evidence is commit-specific.** Always open the GitHub Actions run for the exact final commit; never reuse stale green runs as proof for a new source revision.

## Verified project facts

- Student application ID: com.nealaringale.nextbell
- Admin application ID: com.nealaringale.nextbelladmin
- Android language: Java; modules :app and :admin
- Browser stack: React and Vite
- Android compile/target SDK: 36/36; minimum SDK: 26
- Android build: JDK 17, AGP 8.13.2, Gradle 8.13
- Browser CI runtime: Node.js 22
- Working branch: hackathon
- Data persistence: Android app-private preferences; browser localStorage; Admin local draft state
- Optional AI: Firebase AI Logic, Gemini Developer API model gemini-4-hydrogen, App Check
- Timetable OCR: bundled ML Kit Text Recognition, including Latin and Devanagari

## Root-level project guidance

- [README](../../README.md) — project overview and quick links.
- [SECURITY.md](../../SECURITY.md) — vulnerability reporting and sensitive data guidance.
- [CONTRIBUTING.md](../../CONTRIBUTING.md) — development standards and review checklist.

The supplied Challenge.pdf is not duplicated into the repository. The challenge requirements are mapped in [02 — Problem and challenge alignment](02-problem-and-challenge-alignment.md).
