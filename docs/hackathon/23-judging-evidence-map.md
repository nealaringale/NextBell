# 23 — Judging Evidence Map

## 1. Purpose

This document maps the HackerScale challenge rubric to current NextBell functionality, demonstration evidence and remaining validation. It is not a prediction of score or ranking.

The challenge gives highest impact to problem alignment, working functionality, innovation and real-world usability; medium impact to code quality, security, efficiency and testing; and lower impact to UI/UX, accessibility and documentation. The deliverables also require a public source repository and live deployed app.

## 2. Rubric-to-evidence map

| Criterion | Challenge impact | NextBell response | Strongest proof to show | Evidence gap |
|---|---|---|---|---|
| Problem alignment | High | Campus-focused daily student workspace: timetable, attendance, planner and money | One college-day workflow from next class to attendance to due work | Obtain student observations/interviews; quantify pain only from real evidence |
| Working functionality | High | Native Android product and interactive React/Vite browser-local dashboard | Public web session plus APK on clean device | Verify key actions on final build; capture end-to-end flow |
| Innovation | High | Local timetable extraction with OCR/grid parsing, canonical repository, review gate, student-life modules and optional Study Coach | Import a permitted timetable, review, correct, activate and show downstream consumers | Measure extraction against labelled dataset; demo only tested layouts |
| Real-world usability | High | Offline-first core, local attendance/planner/money, reminders and home widget | Realistic campus-day flow without login/server | Device variability, supported timetable coverage and changing institution data |
| Code quality | Medium | Store/repository boundaries, parser boundaries, typed backup, bounded notification worker | Architecture and tests walkthrough | MainActivity remains large; staged extraction needed |
| Security | Medium | No SMS permissions; notification opt-in, exact source allowlist, bounded queue, backup validation, App Check for AI | Manifest, consent screen, threat model, backup tests | Device revocation tests, App Check enforcement and backup fuzz tests |
| Efficiency | Medium | Local OCR, offline core, exact notification allowlist, bounded queue, locked npm install | Local workflow and actual CI/performance records | No formal battery/memory/startup benchmark yet |
| Testing | Medium | JUnit domain/parser tests, Android CI and web build CI | Latest exact-SHA Actions run and test output | No Android instrumentation UI suite or labelled OCR corpus |
| UI/UX | Low | Native/browser views, responsive layout, focus styles, skip link and larger touch targets | Mobile and web task-completion demo | Visual/user testing still required |
| Accessibility | Low | Keyboard skip link, focus indicator, touch-target CSS and forced-colour styles | Keyboard-only and TalkBack walkthrough | No formal WCAG audit or axe report |
| Documentation | Low | Numbered product, architecture, privacy, security, QA, release, ADR and evidence docs | README/index plus threat model, architecture and test matrix | Must remain synced with final source and verified URLs |

## 3. Recommended live demonstration

Show a concrete student outcome before internals. Adapt the timing to the event instructions.

1. **Problem framing (20–30 sec):** students use separate sources for today's timetable, attendance, due work and spending.
2. **Campus day (45–60 sec):** set/select profile and show next class/week schedule.
3. **Timetable intelligence (45–60 sec):** import a clear permitted timetable PDF/image; show local extraction; point out a warning; correct and confirm only after review.
4. **Daily execution (35–45 sec):** mark attendance and create a due planner item.
5. **Money (25–35 sec):** add manual expense and show budget feedback. Show auto-notification capture only if tested on the exact demo device.
6. **Engineering trust (25–35 sec):** mention offline core, no SMS inbox permission, backup validation, tests and isolated App Check AI.
7. **Close (10–15 sec):** state student value and next measured validation step.

Do not spend most of the presentation reading architecture diagrams. Let the product demonstrate itself.

## 4. Demo success conditions

- [ ] Public app URL opens without authentication.
- [ ] Android artifact comes from same approved source SHA.
- [ ] Timetable fixtures are locally available on demo device.
- [ ] Demo data is synthetic or consented.
- [ ] Timetable input has been tested on same device/API.
- [ ] Notification feature is omitted unless validated on the exact device/OEM.
- [ ] Study Coach shown only if Firebase/App Check has been configured and a real request passed.
- [ ] Fallback recording exists, but does not replace the live app.

## 5. Evidence quality ladder

Prefer:
1. Reproducible behaviour in the public app/APK.
2. Automated result tied to exact commit.
3. Device capture with timestamp/context.
4. Measured result with method/sample size/device context.
5. Architecture/roadmap explanation for work not yet implemented.

A screenshot without source revision, device context or repeatable action is weaker than a reproducible test.

## 6. Metrics to collect before claiming impact

Do not invent adoption or improvement statistics. Collect, where possible:
- time to find next class using existing method vs NextBell;
- time to mark attendance and inspect target;
- time to record a task/deadline;
- timetable extraction precision/recall for day, time, subject, room and batch;
- parser false-positive/negative rate by supported app/template;
- notification burst queue latency and dropped count;
- cold start, OCR duration and peak memory on representative devices;
- task completion rate in a small consented usability test.

Report sample size and method. One demo is not a user study.

## 7. Current readiness verdict

**Product direction:** aligned with the Campus vertical and a recurring student need.

**Engineering:** meaningful local-first features exist and recent hardening addresses sensitive data boundaries. Final CI and physical-device checks still need to pass before claiming release readiness.

**Submission compliance:** incomplete until repository has exactly one branch, repository size is rechecked and the deployed app is opened anonymously. A successful build job is not a successful public deployment.

See [14 — Submission Checklist](14-submission-checklist.md) and [21 — Release and Submission Runbook](21-release-and-submission-runbook.md).
