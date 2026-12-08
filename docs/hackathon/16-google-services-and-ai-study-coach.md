# 16 — Google Services and AI Study Coach

## 1. Integration strategy

NextBell uses Google technologies where they directly support student workflows.

| Google technology | Current use | Why it belongs in NextBell |
|---|---|---|
| ML Kit Text Recognition v2 | Bundled Latin and Devanagari OCR | Read timetable documents locally |
| Android `PdfRenderer` | Local PDF rasterisation | Prepare PDF pages for the on-device timetable parser |
| Firebase AI Logic | Client SDK/proxy for an optional academic assistant | Adds a meaningful academic-assistance capability to the Campus vertical |
| Gemini Developer API — `gemini-4-hydrogen` | Topic explanation, short study plan, practice quiz | Supports learning without automatically using private student records |
| Firebase App Check | Debug attestation and release Play Integrity | Protects direct mobile AI requests from unauthorised clients |

These are not added as a technology checklist. ML Kit solves document intake, Firebase AI Logic powers one deliberately limited feature, and App Check protects that feature.

## 2. What the Study Coach does

The Study screen opens a dedicated AI Study Coach screen with three modes:
1. **Explain concept** — a first-principles explanation, analogy, worked example, key terms and revision questions.
2. **Build a study plan** — a five-day schedule of small study sessions, active recall, practice and a self-check.
3. **Practice quiz** — five progressive questions followed by a separate answer key with explanations.

The student enters the topic. The app does not automatically attach their timetable, profile, roll number, college, attendance, tasks, payment notification previews, merchants or expenses.

## 3. Provider and model selection

The implementation uses:
- Firebase AI Logic Android SDK: `com.google.firebase:firebase-ai`
- Gemini Developer API backend: `GenerativeBackend.googleAI()`
- Model: `gemini-4-hydrogen`
- Firebase Android BoM: `35.2.0`
- Google Services Gradle plugin: `4.6.0`
- Firebase App Check debug provider in debug builds.
- Firebase App Check Play Integrity provider in release builds.

Firebase AI Logic is the client SDK/proxy integration; a Gemini API key is not placed in the APK. For serious production operations, model choice and prompt configuration should eventually move to a controlled Remote Config or server prompt-template strategy after compatibility and abuse controls are designed.

## 4. Free-tier terms and cost caution

As of **8 December 2026**, the official Gemini Developer API pricing page lists standard input and output for Gemini 4 Hydrogen as free of charge on the Free tier. The same table states that Free-tier content may be used to improve Google's products. The Paid tier has different data-use terms.

This distinction matters:
- free access has model-specific quotas and rate limits;
- free-tier eligibility and prices can change;
- the free tier is not presented as a zero-cost production guarantee;
- a paid upgrade changes pricing and terms;
- features such as grounding can have separate costs/availability;
- Firebase AI Logic itself is free to use, but model usage and other Firebase products can have their own billing requirements.

The app's UI explicitly warns about the free-tier data-use condition. Students must not submit personal, identifying, financial, health, confidential or otherwise sensitive information. The feature is optional, requires a consent checkbox for every request, and the current code does not persist the prompt or response.

## 5. Input and privacy safeguards in code

`StudyCoachInputPolicy`:
- rejects empty text;
- caps topic length at 1,200 characters;
- rejects obvious email addresses;
- rejects Indian mobile-number patterns;
- rejects long digit sequences that may be identifiers;
- builds a mode-specific prompt;
- instructs the model not to invent official syllabus facts or citations;
- requests a concise answer under 500 words.

These are best-effort client-side checks, not a guarantee that personal data can never be entered. They do not replace informed consent, App Check, provider quotas or a privacy review.

`StudyCoachUsageStore` maintains a limit of five requests per India-local calendar day. It is a courtesy usage control only: app-data clearing can reset it, so it must not be described as server-enforced anti-abuse or bill protection.

The response appears on the screen and is not written to the profile, local backup or cloud store.

## 6. App Check security

Firebase automatically enforced App Check for Firebase AI Logic in all projects on **2 November 2026**. AI requests without a valid attestation can be rejected.

### Debug build
- `src/debug/.../AppCheckSetup.java` installs `DebugAppCheckProviderFactory`.
- Run the app on an emulator/device and inspect Logcat for the debug token.
- Register it in Firebase Console → Security → App Check → Apps → Manage debug tokens.
- Do not put the token in source control, screenshots or release builds.

### Release build
- `src/release/.../AppCheckSetup.java` installs `PlayIntegrityAppCheckProviderFactory`.
- Register the Android app and relevant signing certificate in Firebase Console.
- Configure and monitor Play Integrity in App Check.
- The release variant does not include the debug provider dependency.

The implementation uses baseline App Check tokens. Replay protection / limited-use tokens are not enabled; do not enable replay protection in Firebase Console until the client implements and tests limited-use tokens.

## 7. Firebase Console setup

1. Create or select a Firebase project.
2. Add an Android app with package name `com.nealaringale.nextbell`.
3. Open AI Services → AI Logic → Get started.
4. Select the **Gemini Developer API** provider (not Agent Platform/Vertex AI, which has different billing requirements).
5. Enable `gemini-4-hydrogen` and review current terms/quotas.
6. Download `google-services.json`.
7. Place it locally at `android/app/google-services.json`. This path is ignored by Git.
8. For local debug runs, obtain and register the App Check debug token.
9. For production, register Play Integrity and the relevant signing certificate.
10. Review AI Logic App Check enforcement and usage metrics before public rollout.

The app still compiles and its local-first features work without Firebase config. The Study Coach reports that Firebase has not been configured.

## 8. Local build configuration

The project-level Gradle file registers Google Services plugin `4.6.0`. The app module applies that plugin only if `google-services.json` exists. This allows contributors to build timetable, attendance, planner and spending features without a Firebase project.

Firebase dependencies use BoM `35.2.0`. Java uses the Guava Android compatibility library and Reactive Streams dependency required by Firebase AI Logic's Java compatibility API.

## 9. GitHub Actions configuration

The Android workflow accepts one optional repository secret:

`NEXTBELL_GOOGLE_SERVICES_JSON_BASE64`

The secret is the Base64-encoded contents of the Firebase JSON config. The workflow:
- decodes it into `android/app/google-services.json` on the ephemeral runner;
- restricts file permissions;
- validates that the Android package name is `com.nealaringale.nextbell`;
- does not print the decoded JSON;
- lets the build continue without Firebase config when the secret is absent.

Base64 commands:

```bash
# macOS / Linux
base64 < android/app/google-services.json | tr -d '\n'

# PowerShell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("android/app/google-services.json"))
```

Do not commit the config file or debug token. The app uses Firebase AI Logic and does not embed a Gemini API key.

## 10. Verification status and release gate

Automated unit tests cover the local topic input policy. Android CI compiles the AI SDK integration and debug/release App Check source sets. This does not prove that a Firebase project has been configured or that a real Gemini request succeeds.

Before describing this feature as live:
- [ ] Firebase project created and Android package registered.
- [ ] Gemini Developer API provider enabled.
- [ ] `google-services.json` configured locally and in CI when required.
- [ ] Debug App Check token registered.
- [ ] One real request completed on a physical device.
- [ ] A no-consent request is blocked.
- [ ] An identifying/oversized topic is blocked before network use.
- [ ] No timetable, attendance, planner, SMS or expense data is included.
- [ ] Release App Check uses Play Integrity and is verified separately.
- [ ] AI usage quotas and pricing are reviewed.

Until these checks pass, call the feature **implemented in source, Firebase configuration required**, not end-to-end validated.

## 11. Why not add every other Google API?

Firebase Authentication, Cloud Firestore, Cloud Messaging, Remote Config and Crashlytics can be valuable, but each creates data, security, permissions, operational or monitoring responsibilities. The current product is a personal student workspace, not an institutional multi-tenant platform. Authentication, cloud sync and Admin announcements are not yet necessary for the core use case. They should be introduced only with a separate data-flow design, least-privilege rules, retention policy and consent model.

The current branch prioritises Google APIs that map directly to demonstrated user needs: ML Kit for timetable ingestion, Firebase AI Logic for academic assistance and App Check to protect the AI request path.

## 12. Official references

- [Firebase AI Logic Android setup and Java API](https://firebase.google.com/docs/ai-logic/get-started?api=dev)
- [Firebase AI Logic pricing](https://firebase.google.com/docs/ai-logic/pricing?api=dev)
- [Gemini Developer API pricing and model-specific Free-tier terms](https://ai.google.dev/gemini-api/docs/pricing)
- [Firebase AI Logic App Check security](https://firebase.google.com/docs/ai-logic/app-check)
- [Firebase Android setup and BoM versions](https://firebase.google.com/docs/android/setup)
- [ML Kit Text Recognition v2 for Android](https://developers.google.com/ml-kit/vision/text-recognition/v2/android)
