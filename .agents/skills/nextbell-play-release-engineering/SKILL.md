---
name: nextbell-play-release-engineering
description: Prepares and validates NextBell Android CI builds, Play Store release bundles, signing, versioning, permission disclosures, privacy links, and release readiness. Use before Play Store, APK/AAB, signing, CI, or version changes.
---

# NextBell Android Release Engineering

## Release safety

- The student application ID is `com.nealaringale.nextbell`. Never change it as part of routine work.
- Student and Admin APKs are separate outputs. Confirm the requested artifact before building or distributing.
- Debug APK builds do not prove Play release readiness.
- A Play release must be signed with the persistent upload keystore. Never use a temporary debug key for a production update.
- Signing secrets are `NEXTBELL_KEYSTORE_BASE64`, `NEXTBELL_KEYSTORE_PASSWORD`, `NEXTBELL_KEY_ALIAS`, and `NEXTBELL_KEY_PASSWORD` in GitHub Actions, or the corresponding local `NEXTBELL_KEYSTORE_PATH` and password/alias environment variables.
- Never ask the user to paste secrets into chat, commit keystores, print secret values, or alter signing configuration without explicit need.
- Check Play Console's current highest versionCode before incrementing. Never assume README examples are the latest published version.
- Review the active branch and workflow conditions in `.github/workflows/android.yml` before pushing tags or dispatching releases.

## Build and validation

The Android student release workflow uses Java 17, Android SDK 35/36, Build Tools 36.0.0, and Gradle 8.13. The release path runs tests/lint and creates a signed AAB/APK. The release build must fail closed if signing material is absent or invalid.

Before a release:
1. Confirm the branch, app version, versionCode, package ID, and Play Console release status.
2. Run `:app:testDebugUnitTest` and appropriate lint/build checks.
3. Validate Firebase Android configuration contains the exact package `com.nealaringale.nextbell` when cloud sync is part of the release.
4. Confirm upload-key secrets exist without disclosing their values.
5. Validate privacy policy and account/data deletion URLs.
6. Check the currently published Google Play policies for SMS and notification access. Policies change; do not rely solely on old repository notes.
7. Check Data safety, prominent in-app disclosure, runtime consent, permission declarations, and actual collection/upload behaviour are consistent.
8. Confirm release notes and test the generated artifact's signature/package/version.
9. Provide a concise go/no-go report with blockers.

## Commands and caution

The documented Android verification command is:

```sh
cd android
gradle --no-daemon :app:testDebugUnitTest :app:lintDebug assembleDebug
```

Signed Play bundle generation is controlled by `.github/workflows/android.yml` and requires verified stable signing credentials. Do not trigger a Play release, upload an artifact, create a tag, or change Play Console settings unless the user explicitly asks for that release action.

Use `.github/PLAY_STORE_RELEASE.md` and `.github/STABLE_SIGNING_SETUP.md` as repository references, then verify any policy-sensitive detail against current official Google Play documentation.
