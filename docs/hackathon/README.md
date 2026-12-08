# NextBell — Hackathon Documentation

This directory is the authoritative documentation pack for the **Campus & Industries | Build Smarter Ecosystems** challenge submission.

NextBell is submitted under the **Campus** vertical. The pack is written against the source code on the `hackathon` branch and the supplied one-page challenge brief. It separates implemented behaviour from prototypes, planned work and validation gaps.

## Read in this order

| Document | Purpose |
|---|---|
| [01 — Executive summary](01-executive-summary.md) | Project thesis, audience, value and current product status |
| [02 — Problem and challenge alignment](02-problem-and-challenge-alignment.md) | Official challenge requirements, chosen campus problem and evidence mapping |
| [03 — Product scope and user journeys](03-product-scope-and-user-journeys.md) | Personas, feature scope, screen map and end-to-end journeys |
| [04 — Feature specification](04-feature-specification.md) | Detailed behaviour of timetable, attendance, planner, money and notifications |
| [05 — System architecture](05-system-architecture.md) | System context, module boundaries, data flows and design decisions |
| [06 — Timetable import engineering](06-timetable-import-engineering.md) | PDF/image intake, on-device OCR, grid parsing, validation and limitations |
| [07 — Data protection and privacy](07-data-protection-and-privacy.md) | Storage, permissions, processing boundaries, backup and threat considerations |
| [08 — Web and Admin applications](08-web-and-admin-applications.md) | React/Vite browser companion and local-only Admin draft tool |
| [09 — Testing and validation](09-testing-and-validation.md) | Existing automated coverage, CI checks, evidence and untested areas |
| [10 — Build, run and CI](10-build-run-and-ci.md) | Local setup, build commands, artifacts and deployment workflow |
| [11 — Live demonstration script](11-live-demo-script.md) | Pre-flight checklist, timed demo flow and recovery plan |
| [12 — Presentation notes](12-presentation-notes.md) | Pitch narrative, slide structure, speaker notes and judge Q&A |
| [13 — Limitations and roadmap](13-limitations-and-roadmap.md) | Current constraints and prioritised next engineering steps |
| [14 — Submission checklist](14-submission-checklist.md) | Requirement-by-requirement readiness and outstanding blockers |
| [15 — Project file structure](15-project-file-structure.md) | Root tree map and explanation of where code, data and docs live |
| [16 — Google services and AI Study Coach](16-google-services-and-ai-study-coach.md) | Current Google SDK/API integrations, Firebase setup, privacy and free-tier caveats |

## Source-of-truth rules

1. **Implementation is authoritative.** If a document and the code disagree, the code wins and the document must be corrected.
2. **A build pass is not a feature-validation pass.** CI proves compilation, lint and the tests it actually runs; it does not prove every workflow works on every device.
3. **No unsupported performance claims.** No OCR accuracy percentage, user adoption figure, time-saving metric or institutional deployment claim is made without measurement.
4. **No implied cloud backend.** The current Android application has no Firebase SDK wiring, network permission or server-side account/data service. The Admin tool saves drafts locally.
5. **Prototype boundaries are explicit.** The React/Vite browser companion and Android app have separate persistence and do not sync automatically.

## Quick facts

- Android application ID: `com.nealaringale.nextbell`
- Android package namespace: `com.nealaringale.nextbell`
- Admin application ID: `com.nealaringale.nextbelladmin`
- Android language: Java
- Browser stack: React 19.3.0 + Vite 8.3.1
- Android compile/target SDK: 36 / 36
- Android minimum SDK: 26
- Android build toolchain: JDK 17, AGP 8.13.2, Gradle 8.13
- Browser CI runtime: Node.js 22
- Current implementation branch: `hackathon`
- Documented source revision: `d950c73df01097b7e2f4a199d7816ad20c968f04`

## Official challenge source

The documentation uses the supplied `Challenge.pdf`, whose problem title is **Campus & Industries | Build Smarter Ecosystems**. Its explicit requirements and judging categories are transcribed and mapped in [02 — Problem and challenge alignment](02-problem-and-challenge-alignment.md). The PDF itself is not duplicated into this repository.



## Additional implementation reference

- [16 — Google services and AI Study Coach](16-google-services-and-ai-study-coach.md): Firebase AI Logic, Gemini free-tier conditions, App Check, privacy and enablement steps.
