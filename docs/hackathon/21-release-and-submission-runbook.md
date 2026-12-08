# 21 — Release, Deployment and Submission Runbook

## 1. Purpose

This runbook produces one reproducible public submission. Source, Android artifact, browser deployment, documentation and submitted URLs must refer to one approved commit.

## 2. Challenge submission invariants

The supplied challenge requires a public GitHub repository under 10 MB, exactly one branch, complete source, a README with the required project explanation, a live public application URL and no more than two attempts. Non-compliance may lead to disqualification.

The current development repository has a multi-branch history. Do not delete branches until the owner explicitly approves a preservation and submission plan. The safer option is a dedicated one-branch submission repository created from a verified snapshot.

## 3. Freeze candidate source

1. Confirm all intended changes are on hackathon.
2. Review the diff and commits since the previous candidate.
3. Ensure no unrelated Play Store/release changes have entered.
4. Run Android unit tests and lint.
5. Run the browser production build.
6. Review the merged Student manifest and secret exclusions.
7. Freeze the candidate commit SHA in a release record.
8. Any subsequent edit creates a new candidate and requires checks again.

Example:

~~~bash
git fetch origin
git switch hackathon
git pull --ff-only origin hackathon
git status --short
git log -10 --oneline
~~~

## 4. Local verification

From repository root:

~~~bash
npm ci
npm run build
~~~

From android/:

~~~bash
gradle --no-daemon :app:testDebugUnitTest
gradle --no-daemon :app:lintDebug
gradle --no-daemon :app:assembleDebug
~~~

Do not treat the presence of a workflow as proof that its checks passed. Confirm the checks completed for the exact candidate SHA.

## 5. GitHub Actions verification

For the frozen commit, record:
- Android workflow run and every job result;
- browser build workflow and every job result;
- Pages build and deploy job results;
- artifact names and uploaded artifact availability;
- any skipped release AAB job and its exact reason.

Debug APK production is separate from the signed Play AAB job. Do not present a debug APK as a Play Store release.

The run must match the candidate SHA. A green run for another SHA is not evidence for the final build.

## 6. Firebase release configuration

Core local workflows build without Firebase configuration. Study Coach requires:
- Firebase Android app registered as com.nealaringale.nextbell;
- AI Logic enabled and correct Gemini Developer API provider/model selected;
- google-services.json supplied locally or through designated CI secret;
- debug token registered only for development;
- Play Integrity provider enabled and release signing configured;
- App Check enforcement enabled and observed in Firebase metrics.

Do not enable AI in the live demo until a real request succeeds with intended App Check enforcement. The five-request client counter is not a server-side quota. Recheck provider terms, model availability, quotas and billing before presenting it.

## 7. GitHub Pages deployment

Workflow: .github/workflows/deploy.yml.

Verify repository Settings → Pages:
- Build and deployment source is GitHub Actions.
- github-pages environment exists and deployment rules permit the intended workflow/branch.
- Workflow has only necessary deployment permissions.

After workflow completion:
1. Confirm build job succeeded.
2. Confirm deploy job succeeded.
3. Capture the deployment URL emitted by the deploy step/environment.
4. Open it in an incognito/private browser without GitHub login.
5. Check CSS, JS, fonts, images and service-worker assets under /NextBell/.
6. Exercise actual web interactions, not only the landing screen.
7. Confirm deployment corresponds to candidate source.

A static build or Pages artifact upload does not prove that deploy succeeded or that the site is reachable publicly.

## 8. One-branch repository packaging

Do not submit the existing multi-branch development repository until the one-branch rule is satisfied.

Preferred approach:
1. Preserve the original development repository and its branches.
2. Create a new public submission repository after approval.
3. Export the frozen hackathon source snapshot to the new repository with exactly one branch.
4. Confirm branch count is exactly one.
5. Confirm repository size is below 10 MB.
6. Verify complete source, README and docs.
7. Exclude secrets, signing keystores, generated APK/AAB, local data exports and private student content.
8. Deploy from the submission repository or verify the deployed site is tied to the exact snapshot.
9. Submit the new repository and live URL.

If the existing repo is to be reused, archive required history and obtain explicit approval before branch pruning. Selecting hackathon in the UI is not equivalent to repository branch count = 1.

## 9. Artifact identity

For each APK/AAB:
- record file name and SHA-256;
- record package ID, version name and version code;
- record Actions run URL and source SHA;
- install the exact downloaded artifact;
- perform in-place update only when package and signer match.

Never upload Play signing keys or private configuration to the public repository.

## 10. Submission-attempt control

The challenge allows at most two attempts. Do not submit while:
- branch count or public repository size is unresolved;
- Android checks are failed;
- the public deployment has not been opened anonymously;
- the repository contains secrets or test data;
- the demo artifact has not been tested on the actual device.

Record attempt count before clicking submit.

## 11. Release record template

| Field | Final value |
|---|---|
| Candidate commit SHA | |
| Submission repository URL | |
| Submission branch | |
| Branch count verified | |
| Repository size verified | |
| Android CI run URL | |
| Browser CI run URL | |
| Pages deploy run URL | |
| Live public URL | |
| Student APK filename/SHA-256 | |
| Student package/version | |
| Demo device | |
| Firebase/App Check status | |
| Attempt count before submission | |
| Submission timestamp | |
| Owner sign-off | |

## 12. External gates

Source changes cannot by themselves:
- reduce the original repo to one branch without a preservation decision;
- change GitHub Pages settings/environment protection;
- validate the live URL in an anonymous browser session;
- perform physical-device QA;
- submit or preserve one of the competition attempts.

Keep these gates marked blocked until the required owner/platform action and evidence exist.
