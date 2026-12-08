# 10 — Build, Run and CI

## 1. Toolchain

### Android

| Tool | Repository configuration |
|---|---|
| JDK | 17 |
| Android Gradle Plugin | 8.13.2 |
| Gradle | 8.13 |
| Compile SDK | 36 |
| Target SDK | 36 |
| Minimum SDK | 26 |
| Android Build Tools | 36.0.0 |
| Student application ID | `com.nealaringale.nextbell` |
| Admin application ID | `com.nealaringale.nextbelladmin` |

The repository uses a Gradle multi-module Android project under `android/` with modules `:app` and `:admin`.

### Browser

| Tool | Repository configuration |
|---|---|
| Node.js | 22 in CI |
| Package manager | npm |
| React | 19.3.0 |
| Vite | 8.3.1 |

The browser application is at the repository root and uses `src/`, `public/`, `index.html`, `package.json` and `vite.config.js`.

## 2. Build the Android project locally

Install JDK 17, Android SDK Platforms 35 and 36, Build Tools 36.0.0 and Gradle 8.13. Confirm the tools are available:

```bash
java -version
gradle --version
```

Then run the same core command used by the Android CI workflow:

```bash
cd android
gradle --no-daemon :app:testDebugUnitTest :app:lintDebug assembleDebug
```

The root-level `assembleDebug` task builds the debug variants of the included Android application modules, as used by the configured CI artifact paths.

### Expected student output

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

### Expected Admin output

```text
android/admin/build/outputs/apk/debug/admin-debug.apk
```

The APKs are debug builds for development/demo use. A debug APK is not a Play Store AAB.

## 3. Install on a test Android device

Enable Developer Options and USB debugging on the test device, connect it and verify the device is visible:

```bash
adb devices -l
```

Install the student debug APK:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

When running the command from the `android/` directory, the path above is relative to that directory. If installing from the repository root, use:

```bash
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

An in-place update requires the same package ID and signing certificate as the installed build. If Android reports a signature conflict, do not uninstall before exporting any local data you need to retain.

## 4. Run the browser companion locally

From the repository root:

```bash
npm ci
npm run dev
```

Open the local URL printed by Vite. The app should not be opened by double-clicking `index.html`; it uses JSX modules and requires the dev server or a production static server.

### Production build

```bash
npm run build
npm run preview
```

Vite writes the static build to `dist/`. The configured production base path is `/NextBell/` for GitHub Pages.

## 5. GitHub Actions workflows

### Android workflow

File: `.github/workflows/android.yml`

The workflow runs on selected development/release branch pushes, pushes to tags matching `nextbell-v*`, pull requests to `main`, and manual dispatch. Its debug job:
- configures Java 17;
- installs Android SDK Platforms 35/36 and Build Tools 36.0.0;
- configures Gradle 8.13;
- runs unit tests, debug lint and debug assembly;
- uploads `NextBell-student-debug-apk` and `NextBell-admin-debug-apk`.

A separate `release-aab` job is gated to manual/tag/release-line events and requires the persistent upload-keystore secrets. This release path is distinct from hackathon debug validation.

### Browser build workflow

File: `.github/workflows/web-local-check.yml`

It configures Node.js 22, runs `npm ci` and `npm run build`. It verifies that the browser prototype builds from the lockfile.

### Website deployment workflow

File: `.github/workflows/deploy.yml`

It builds the Vite app, configures GitHub Pages, uploads `dist/` and deploys the Pages artifact for non-PR runs. Its push trigger is defined in the workflow file; a manual dispatch can also be used. The workflow must be run against the intended branch and the resulting public URL opened before it is submitted to judges.

## 6. Firebase and release secrets

The current `hackathon` branch does not require Firebase configuration to compile or build its Android APKs. Bundled ML Kit and local storage keep core features available without a Firebase project. Firebase config is optional and enables the AI Study Coach only. The release AAB job separately uses four upload-signing secrets; those are not required for debug APK builds.

Do not add secret values to source files, documentation, screenshots or logs. The repository's `.gitignore` excludes `google-services.json`, `.env` files and the configured upload keystore.

A `firebase.json` file exists at the repository root and refers to a Firestore rules file that is not present in this branch. It is not wired into the current Android/browser implementation.

## 7. Build troubleshooting

| Symptom | Check |
|---|---|
| Java version mismatch | Confirm JDK 17 is first on PATH and `JAVA_HOME` points to it |
| Android SDK platform missing | Install Platforms 35/36 and Build Tools 36.0.0 |
| Gradle version mismatch | Use Gradle 8.13 |
| Browser page opened as blank/file error | Start with `npm run dev`; do not open `index.html` via `file://` |
| Browser assets 404 on Pages | Confirm Pages path and `vite.config.js` base `/NextBell/` |
| Notification not received | Check notification permission, channel settings, alarm restrictions and OEM battery optimisation |
| Automatic payment detection unavailable | Check exact source package, Android notification-listener access, in-app opt-in and supported notification preview format |
| Notification tracking unavailable | Check that Android notification-listener access is enabled in system settings |
| Timetable import returns an error | Retry with a clear, straight-on PDF/image and verify batch/roll context; use manual correction where appropriate |

## 8. Release hygiene

Before the hackathon demo:
- build from the exact commit to be submitted;
- install the artifact on the actual demo device;
- disable development-only network assumptions;
- verify permissions on that device;
- test the first screen without relying on a warm app process;
- keep a fallback APK and recorded demo clip;
- verify the deployed website URL from an incognito/unauthenticated browser.


## 9. Optional Firebase setup for the AI Study Coach

The local-first app builds without Firebase configuration. To use the optional Gemini feature:

1. Create/select a Firebase project.
2. Register an Android app with package name `com.nealaringale.nextbell`.
3. Open Firebase Console → AI Services → AI Logic → Get started.
4. Choose the **Gemini Developer API** provider.
5. Enable `gemini-4-hydrogen` and review current terms and quotas.
6. Download `google-services.json` and place it locally at `android/app/google-services.json`. The file is ignored by Git.
7. Build/run a debug variant, copy the App Check debug token from Logcat and register it in Firebase Console.
8. Before a public release, register Play Integrity and the appropriate app/signing certificate.

For GitHub Actions, Base64-encode the file and set the optional repository secret `NEXTBELL_GOOGLE_SERVICES_JSON_BASE64`. The Android workflow decodes it only in the ephemeral runner, checks the package name and never prints the JSON. Without the secret, the build still runs but the AI feature remains unavailable.

```bash
# macOS / Linux
base64 < android/app/google-services.json | tr -d '\n'

# PowerShell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("android/app/google-services.json"))
```

Do not commit the config file or the App Check debug token. The app uses Firebase AI Logic and does not embed a Gemini API key. See [16 — Google services and AI Study Coach](16-google-services-and-ai-study-coach.md).
