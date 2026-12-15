# Microsoft Store preparation — NextBell Desktop 0.7.2

This branch prepares the existing Electron desktop client for Microsoft Store packaging. It preserves the NSIS installer used for direct downloads and adds an AppX package target for Store testing/submission.

## Current desktop scope

The 0.7.2 desktop client packages the React planner UI in Electron. The documented working areas are Today/Week timetable, attendance, planner, manual expense/income tracking, themes, local persistence, JSON backup/restore, and optional Firebase email sign-in/Firestore sync.

Important limitations that must be disclosed in the Store listing:
- The desktop timetable data currently contains NMIET First Year Engineering Division B only.
- Android-only SMS ingestion, notification-listener access, Android alarms, and the Android home-screen widget are not included in the desktop build.
- This is a separate desktop client, not an Android APK running on Windows.

## Build outputs

On a Windows runner, the existing desktop workflow builds both:
- NSIS installer (.exe) for direct distribution.
- AppX package (.appx) for Microsoft Store packaging and local validation.

Build locally from the repository root on Windows:

```powershell
npm ci
npm --prefix desktop install
npm run desktop:test
npm --prefix desktop run dist
```

The outputs are written to `desktop/release/`.

## Reserved Store identity

The product name **NextBell** has been reserved in Partner Center. The following values were copied from its Product identity page and configured in `desktop/electron-builder.yml`:

| AppX manifest field | Exact Partner Center value |
|---|---|
| `Identity/Name` | `Neal-Aringale.NextBell` |
| `Identity/Publisher` | `CN=8E962FBE-76AA-48FF-A091-AAE248A4523A` |
| `Properties/PublisherDisplayName` | `Neal-Aringale` |
| `Properties/DisplayName` | `NextBell` |

The desktop package's Electron app ID (`com.nealaringale.nextbell.desktop`) remains the application identifier for Electron/NSIS and is distinct from the Store package identity.

The package is not ready for submission until the generated AppX manifest is inspected and these values are confirmed byte-for-byte, the package is tested on Windows, and the certification checks are completed.

## Brand assets included in this branch

The desktop build resources now include the NextBell vector app icon at `desktop/build/icon.svg` and the four AppX tile images under `desktop/build/appx/` (`StoreLogo.png`, `Square44x44Logo.png`, `Square150x150Logo.png`, and `Wide310x150Logo.png`). The Windows build should be checked for these assets in the generated package before submission.

## Before submission

- Test installation, launch, sign-in, local data, backup/restore, and cloud sync on a clean Windows 10/11 machine.
- Run the Windows App Certification Kit and resolve applicable failures.
- Verify that the published privacy-policy URL describes both Android and Windows desktop behavior. The policy draft in this branch adds the desktop explanation; it must be deployed to the public URL before submission.
- Prepare actual Store listing screenshots, logos, app description, category, age-rating answers, and support contact.
- Keep the description honest about the Division B timetable limitation and desktop-only feature set.

## Privacy policy

Current public URL: https://nealaringale.github.io/NextBell/privacy-policy.html

The desktop client stores its own records in its private Electron profile. Cloud sync is optional and uses the user's authenticated Firebase account when enabled. Desktop does not implement Android SMS ingestion or notification-listener access.

## Versioning

The package uses the desktop version from `desktop/package.json` (currently `0.7.2`). Before any Store update, increment the application/package version according to Microsoft Store package version rules and rebuild. Do not reuse a lower package version for an update.

## References

- Microsoft Store Win32 distribution: https://learn.microsoft.com/windows/apps/distribute-through-store/how-to-distribute-your-win32-app-through-microsoft-store
- Microsoft Store MSIX readiness checklist: https://learn.microsoft.com/windows/apps/publish/store-readiness-checklist
- electron-builder AppX target (v26): https://www.electron.build/v26/docs/appx/
