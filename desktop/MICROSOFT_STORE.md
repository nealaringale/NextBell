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

## Store identity is still required

Do not submit the first test AppX package until the app has been reserved in Partner Center and the package identity is matched exactly.

1. Register/verify the Microsoft Store developer account.
2. In Partner Center, create a new product and reserve the name **NextBell**.
3. Open the product's **Product identity** page.
4. Copy the exact **Identity name**, **Publisher**, and **Publisher display name** values.
5. Set `appx.identityName` and `appx.publisher` in `desktop/electron-builder.yml` to the exact Partner Center values. Confirm `publisherDisplayName` also matches the Partner Center value.
6. Rebuild the AppX package after identity is configured.

The desktop package's Electron app ID (`com.nealaringale.nextbell.desktop`) is not a substitute for the Store package identity. Never guess the Partner Center identity or publisher string.

Until those values are supplied, the AppX output from this branch is a test package only and is not the final Store upload.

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
