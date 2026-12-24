# NextBell Faculty username/password accounts
Faculty sign-in uses a unique username and password; no email is required. CSV columns: teacherName,username,departmentId,subjectCodes,staffId. Usernames are 3–30 characters using letters, numbers, dot, underscore or hyphen.

The provisioner creates Firebase Auth identities under `faculty.nextbell.invalid`, a non-deliverable internal identity domain, not a mailbox. It generates random temporary passwords and writes them to a local credentials CSV with owner-only permissions. Deliver each password privately and delete the file. Never commit it.

On a trusted administrator machine with Firebase Admin credentials, run `npm run lint`, then `npm run provision:faculty -- --input .\\faculty.csv --institution NMIET` for dry-run. After NMIET approves the roster and assignments, run with `--apply`. Each teacher gets an explicit `subjectCodes` allow-list enforced by Firestore rules. Authorised HOD/management must assign timetable sessions to teacher UIDs. Lost passwords require administrator reset.
