# 14 — Hackathon Submission Checklist

## 1. Official requirements

The supplied challenge brief specifies:
- public GitHub repository;
- repository smaller than 10 MB;
- repository contains only one branch;
- live deployed application link;
- complete source code;
- README describing problem, chosen vertical, solution, approach, technology stack and assumptions;
- maximum two submission attempts.

The brief notes that non-compliance may result in disqualification.

## 2. Current repository audit

Audit performed against `nealaringale/NextBell` `hackathon` branch on 8 December 2026.

| Check | Observed state | Decision |
|---|---|---|
| Repository visibility | Public | Pass |
| Repository size | GitHub metadata reports 1,055 KB on the current audit | Under 10 MB at audit time; re-check in submission repository |
| Branch count | 23 remote branches, re-counted 8 December 2026 | **Fail — single-branch rule not met** |
| Hackathon source branch | `hackathon` | Present |
| Root README | Updated with problem, vertical, solution, stack, assumptions and links | Present |
| Detailed documentation | `docs/hackathon/` (23 numbered pages), plus root SECURITY.md and CONTRIBUTING.md | Present; keep synced to source |
| Android source | `android/app` and `android/admin` | Present |
| Browser source | `src/`, root Vite files and `public/` | Present |
| Android CI | Workflow configured; latest run for the current head is not yet verified in this audit | Verify |
| Browser build CI | Workflow configured; latest run for the current head is not yet verified in this audit | Verify |
| Public deployment | Deployment workflow exists | **Live URL must be verified** |
| Maximum two attempts | Controlled by submitter/team | Do not spend an attempt before all checks pass |

## 3. Critical single-branch issue

The brief explicitly says the public repository must contain only one branch. The existing `NextBell` repository currently has 23 branches, including `main`, `playstore`, `dev`, `hackathon`, feature/fix branches, a Pages branch and backup/release branches.

This is a real submission blocker. Documentation does not make the branch count compliant.

**Do not delete the other branches without a deliberate repository-preservation decision.** They may contain development history or release work that the project still needs. Before submission, the owner must choose one of these controlled approaches:

1. Preserve the current development repository and create a dedicated one-branch submission repository containing the approved snapshot; or
2. Archive/export all required history, then remove all remote branches except the designated submission branch after confirming that this will not disrupt release work.

If the judging portal checks the existing repository exactly as the brief states, submitting it with 23 branches may violate the rule. The team should not assume that selecting the `hackathon` branch is equivalent to having only one branch.

## 4. Public deployment

The repository contains:
- `.github/workflows/deploy.yml` — Vite build and GitHub Pages deployment;
- `vite.config.js` — production base path `/NextBell/`;
- `src/` — React/Vite browser application;
- `public/service-worker.js` — browser app-shell caching.

Before submission:
- run the deployment workflow against the exact `hackathon` commit;
- open the deployment URL in an incognito/unauthenticated browser;
- verify all assets load under the `/NextBell/` base path;
- confirm the service worker registers over HTTPS;
- test the main interactive flows;
- record the final live URL and deployment run in the submission notes.

A workflow file is not proof that a public deployment is currently live. The live URL is not marked as verified in this documentation pack.

## 5. Source and documentation

- [Root README](../../README.md) explains the problem, vertical, solution, approach, technology and assumptions.
- [Hackathon documentation index](README.md) links the detailed technical/product documents.
- [Project file structure](15-project-file-structure.md) maps the codebase.
- [Presentation notes](12-presentation-notes.md) contains the pitch narrative and Q&A.

## 6. Technical verification

Before final submission, record:
- final `hackathon` commit SHA;
- Android Actions run URL and result;
- web build Actions run URL and result;
- deployed website URL;
- APK file name/hash used for the live demo;
- demo device model and Android version;
- any known limitations shown to the judges.

## 7. Submission packaging checklist

- [ ] Confirm the selected repository is public.
- [ ] Confirm GitHub repository size remains below 10 MB.
- [ ] Resolve the one-branch requirement.
- [ ] Confirm there are no secrets, keystores, personal data exports or private test files committed.
- [ ] Confirm Android and browser checks pass on the final commit.
- [ ] Confirm the live site opens without authentication.
- [ ] Test the demo on the actual device and network.
- [ ] Ensure the root README links to the challenge documentation.
- [ ] Prepare the presentation and demo script.
- [ ] Redact personal information in screenshots/videos.
- [ ] Confirm the number of submission attempts used remains within the maximum of two.
- [ ] Submit the correct repository and live deployment URLs.

## 8. Final decision rule

Do not describe the submission as fully compliant until the branch-count rule and public deployment URL are verified. They are external submission conditions and cannot be satisfied by documentation alone.


## Optional AI demonstration checklist

- [ ] Firebase AI Logic is enabled and Gemini Developer API is selected.
- [ ] `gemini-4-hydrogen` is available on the chosen project's current tier.
- [ ] `google-services.json` is not committed.
- [ ] Debug App Check token is registered in Firebase Console and not in source control.
- [ ] Release uses Play Integrity rather than the debug provider.
- [ ] Privacy notice is visible before every request and consent is required.
- [ ] Demo uses a non-personal academic topic.
- [ ] One real response has been tested on the demo device.
- [ ] No timetable, attendance, planner, SMS or expense data is included.
- [ ] Free-tier data-use terms and the no-zero-cost-guarantee caveat are explained.
