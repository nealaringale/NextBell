# Security Policy

## Scope

This policy covers the public NextBell source repository, Android Student and Admin applications, React/Vite browser companion, project documentation and GitHub Actions workflows.

The current development target is the `hackathon` branch. A successful build, automated test run or dependency scan is not a penetration test and does not certify the application as secure.

## Reporting a vulnerability

Please do not publish exploitable details, access tokens, private signing material, real student records, payment notification previews or unredacted backups in a public issue.

Use GitHub's **Report a vulnerability / Private vulnerability reporting** flow in the repository Security tab when it is enabled. If the option is unavailable, contact the repository maintainers through a private GitHub channel before disclosing technical details publicly. Do not assume that a public issue is a safe disclosure channel.

A useful report includes:
- affected branch, commit SHA and application surface;
- Android/API level, browser version or CI environment;
- a concise impact statement and reproducible steps;
- the smallest proof-of-concept possible, with all real personal and financial data replaced by synthetic values;
- any relevant crash/log excerpt after secrets, notification text and identifiers have been redacted.

Please allow maintainers reasonable time to investigate and coordinate a fix before public disclosure. No formal response-time SLA is currently promised.

## Security-sensitive areas

The project treats the following as high-sensitivity boundaries:
- Android notification-listener access and payment-notification previews;
- student profile, timetable, attendance, planner and expense records;
- readable JSON backup and restore;
- the optional Firebase AI Logic Study Coach request path;
- Firebase project configuration, App Check debug tokens and release signing material;
- GitHub Actions tokens, workflow permissions and third-party actions;
- browser localStorage and the browser application's same-origin attack surface.

## Secret handling

Never commit:
- `google-services.json`;
- Firebase App Check debug tokens;
- upload keystores or private keys;
- passwords, API keys or service-account credentials;
- real student backups, notification payloads or personal test exports.

Use repository/organization Actions secrets for CI-only values. If a secret is exposed, deleting the latest copy is not sufficient: revoke or rotate it at the issuing service, inspect repository history and logs, and rebuild affected artifacts.

## Maintainer response checklist

1. Reproduce the report against the stated commit.
2. Establish whether real data, credentials or distribution artifacts may be affected.
3. Contain the issue and rotate exposed credentials where needed.
4. Implement a minimal fix and regression test.
5. Review repository history, CI logs and generated artifacts for exposure.
6. Update documentation, privacy disclosures and release notes when actual data practices change.

## Known limitations

NextBell has not been independently penetration-tested or formally certified. The notification-listener permission is broad at the Android platform level even though the app filters supported source packages. The Study Coach relies on correct Firebase App Check project enforcement. The browser companion stores data in localStorage, and exported backups are readable JSON. These residual risks are documented in [the threat model](docs/hackathon/17-security-threat-model.md).

This policy is informational and does not replace platform, regulatory or institutional security review.
