# NMIET FE Division B — faculty seed draft

Prepared from the saved official FE Division B Semester I timetable (AY 2026–27, effective 16 September 2026).

This CSV uses the same column structure as the faculty provisioning importer. It is **not import-ready** until the institutional email address for each teacher is confirmed and entered. Blank email values are deliberately left blank; do not guess addresses.

The timetable lists these subject assignments:

| Teacher | Course code | Subject |
|---|---|---|
| Prof. Vrushali Gujar | FE25BS101 | Linear Algebra and Multivariable Calculus |
| Prof. Rupali Jagnade | FE25BS102 | Engineering Physics |
| Prof. Arti S. Bindu | FE25ES102 | Electrical Engineering |
| Prof. Santosh Dabhole | FE25ES103 | Engineering Graphics |
| Prof. Sanket Sontakke | FE25ES105 | Fundamentals of Programming Languages |
| Prof. Mujaid Shaikh | FE25VS101 | Design Thinking and Innovation |
| Prof. Amol Bade | FE25AE101 | Communication Skills in Corporate World |

Before provisioning, NMIET administration should confirm that these assignments still match the current timetable revision and supply the teachers' actual existing mailboxes. The B2 student cohort falls in Division B's roll range 26–50; the staff subject assignments themselves are for Division B.

## Next step

1. Fill the `email` column with verified existing institutional mailbox addresses.
2. Confirm the approved mailbox domain and set `FACULTY_EMAIL_DOMAIN`.
3. Run the provisioning tool's dry run; it refuses blank/invalid email addresses.
4. Only then use `--apply` to create Firebase sign-in accounts and send password-setup and email-verification links.

This tool creates Firebase identities and app access. It does **not** create email mailboxes or alias addresses; NMIET IT must create those first.
