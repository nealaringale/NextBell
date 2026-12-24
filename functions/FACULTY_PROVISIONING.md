# Faculty account provisioning

This tool creates **Firebase Authentication accounts** and institution membership documents for approved teachers, then emails each teacher a secure password-setup link and an email-verification link.

It does not create mailboxes. The email addresses in the roster must already exist and be controlled by the institution. Ask college IT to create the actual mailboxes or aliases first.

## Roster CSV

Use these required columns:

```csv
teacherName,email,departmentId,subjectCodes,staffId
Prof. Example,prof.example@your-approved-domain.edu,CE,ESC102;PHY101,STAFF-001
```

- `email`: an existing institutional mailbox.
- `departmentId`: for example `CE`.
- `subjectCodes`: exact timetable subject codes, separated by semicolons (maximum 30 per teacher for the Android query).
- `staffId`: optional institutional staff identifier.

The sample row is only a format example. Replace it with a roster approved by NMIET. Do not upload student data here.

## Configure the trusted administrator machine

Use a machine controlled by the institution's Firebase administrator. Never commit credentials.

PowerShell example:

```powershell
$env:GOOGLE_APPLICATION_CREDENTIALS = "C:\\secure\\nextbell-firebase-admin.json"
$env:NEXTBELL_FIREBASE_PROJECT_ID = "next-bell-f484e"
$env:NEXTBELL_INSTITUTION_NAME = "NMIET"
$env:FACULTY_EMAIL_DOMAIN = "your-approved-domain.edu"

$env:SMTP_HOST = "smtp.your-provider.example"
$env:SMTP_PORT = "587"
$env:SMTP_SECURE = "false"
$env:SMTP_USER = "your-smtp-user"
$env:SMTP_PASS = "your-smtp-app-password"
$env:SMTP_FROM = "NextBell Faculty <no-reply@your-approved-domain.edu>"
```

Use an SMTP app password or a dedicated transactional mail credential. Do not use a personal mailbox password.

## Validate first (no changes)

```powershell
cd functions
npm install
npm run lint
npm run provision:faculty -- --input .\\faculty.csv --institution NMIET
```

The default is a dry run. It creates no users and sends no messages.

## Create and invite accounts

After the institution approves the CSV and the dry-run output:

```powershell
npm run provision:faculty -- --input .\\faculty.csv --institution NMIET --apply
```

For each teacher the script:
1. Creates a Firebase Authentication account without a known/shared password.
2. Creates `institutions/NMIET/members/{uid}` with role `teacher`, department and explicit `subjectCodes`.
3. Sends a one-time password-setup link and email-verification link.
4. Removes the newly created user and membership if invitation delivery fails.

Teachers choose their own passwords. No passwords or reset links are printed to the terminal.

## Assigning timetable sessions

The membership's `subjectCodes` is the teacher's subject allow-list. Each official session must also contain:
- `teacherUid`: the Firebase UID created for that teacher;
- `departmentId`: the same department as the teacher membership;
- `subjectCode`: one of that membership's `subjectCodes`;
- `divisionId` and `batchId`: the official class scope.

A trusted HOD/management workflow must create or update those session documents. Teachers cannot assign themselves to a subject or edit official timetable ownership. Session rosters must be synchronised by the trusted provisioning process/Cloud Functions.

The Firestore rules enforce this scope on reads and writes for sessions, rosters, official attendance, assignments, grades, announcements, resources, lesson plans, feedback summaries and private teacher notes. UI filtering alone is not treated as a security boundary.

## Important deployment note

Firestore rules can be deployed independently. The existing roster/session sync Cloud Functions are still not deployed on the Firebase Spark plan. The current account invitation script runs locally from a trusted administrator machine and does not require Cloud Functions deployment.
