# 02 — Problem and Challenge Alignment

## 1. Official challenge

The supplied challenge brief is titled:

**Campus & Industries | Build Smarter Ecosystems**

It asks teams to identify and solve a real-world problem in either a campus environment or an industrial/business environment by building an innovative, functional and deployable software application. The brief allows teams to select the problem, audience and technology stack. Its campus examples include student utilities, academic assistance, career development, placement preparation, event management, campus automation and analytics.

The development requirements call for a functional website using React/Next, a web application, Streamlit or an interactive dashboard; meaningful functionality and practical usability; and a deployed application with a public access link.

The brief also lists the following submission constraints:
- Maximum of two submission attempts.
- Public GitHub repository under 10 MB.
- Repository must contain only one branch.
- Git and GitHub must be configured before development.
- Non-compliance may result in disqualification.

Required submission items are a public GitHub repository link, live deployed application link, complete source code and a README explaining the problem, selected vertical, solution, approach, technology stack and assumptions.

## 2. Chosen vertical: Campus

NextBell selects **Campus**. It is not an industrial workflow or inventory-management product. Its users are students who need to manage academic schedules and related personal responsibilities.

## 3. Problem framing

### Problem statement authored for this project

A student's recurring campus workflow is spread across separate sources: a class timetable, attendance notes, assignment/exam reminders and spending records. These sources describe one student's day, but do not naturally present one joined view. Students must repeatedly switch contexts and manually remember how a schedule affects attendance, upcoming work and daily decisions.

NextBell proposes a local-first workspace that brings these daily records into one student-facing application.

### Why this is a defensible campus problem

- **Frequent interaction:** students consult class schedules and deadlines repeatedly during a normal academic week.
- **Time sensitivity:** a class has a start time and location; attendance must be associated with the correct meeting; assignments have due dates.
- **Personalisation:** class schedules may vary by college, division, roll number or practical batch.
- **Practical feasibility:** the application can provide value using a device-local timetable, ledger and reminder system without requiring an institution to deploy a central backend first.

### Assumptions that must be validated

The current repository does not contain a representative student survey, campus process audit or measured time-saving study. The following are product assumptions:
1. Students experience meaningful friction from using separate tools for their schedule, attendance, tasks and spending.
2. A timetable-centred Home view is more useful than opening independent feature screens first.
3. Students are willing to record attendance and tasks manually when the workflow is quick.
4. Local storage is acceptable for an individual student's initial use case, even though it does not provide automatic multi-device synchronisation.
5. Timetable import will reduce manual setup when the source document is clear and structurally supported.

A pilot should test these assumptions. Do not present them as proven research results.

## 4. Requirement-to-implementation mapping

| Official challenge requirement | NextBell evidence | Current status |
|---|---|---|
| Select a campus or industry problem | Student day planning and academic/personal workflow | Aligned to Campus |
| Build a functional software application | Native Android app plus React/Vite browser companion | Implemented in source |
| Use React/Next, web app, Streamlit or dashboard for the website requirement | Root `src/` is a React/Vite interactive dashboard | Present; public deployment must be verified |
| Demonstrate meaningful functionality | Timetable, attendance, tasks, money records, reminders and profile flows | Implemented with scope limits |
| Provide a deployed public access link | GitHub Pages workflow builds and deploys the Vite app | Workflow exists; verify live URL before submission |
| Provide complete source code | Android, browser, Admin, tests and workflows are in this repository | Present |
| README explains problem, vertical, solution, approach, stack and assumptions | Root README and this document set | Present after documentation update |
| Public repository under 10 MB | GitHub repository metadata reported approximately 1.1 MB at audit time | Within limit at audit time; re-check before submission |
| Repository contains only one branch | Repository currently exposes 23 branches | **Not compliant; must be resolved before submission** |
| Maximum two attempts | Team controls final submission attempts | Operational checklist required |

## 5. Product scope and practical usability

NextBell's primary Android user journey begins with a student profile and a college/division/batch selection, or with a custom timetable import. The timetable becomes the schedule source used by Home, Week, attendance course lists, class alarms and the widget.

The web companion is a separate browser-local prototype. It provides a React dashboard experience and is the web-facing element for the challenge's website requirement. It uses browser storage and static asset caching; it is not a full web client for the Android app and does not sync with it.

This distinction matters in the demo: the browser app should be shown as an interactive companion/prototype, while the native Android app should be used to demonstrate the full timetable-import flow and local reminder/widget integration.

## 6. Innovation and differentiation

The most technically distinctive workflow in the current branch is personal timetable ingestion:
- source document selection on-device;
- local PDF rendering or image decoding;
- bundled OCR;
- table-geometry detection and cell-constrained OCR for ruled timetables;
- handling of merged period cells and visible subrows/batch labels where detectable;
- validation, overlap review and manual editing;
- explicit confirmation before a schedule becomes active.

The distinction is not that NextBell uses an undisclosed generative model. It does not. The distinction is the integration of local document extraction with a timetable repository that feeds multiple existing student workflows.

## 7. Impact model

The project does not yet have measured adoption, time saved or attendance improvement. Its intended impact can be evaluated using the following measures:

| Outcome area | Pilot measure | Collection method |
|---|---|---|
| Schedule awareness | Time to identify next class, time and room | Task observation |
| Timetable onboarding | Time from upload to approved schedule; correction count | Import-session log or moderated observation |
| Attendance visibility | Percentage of held sessions recorded; number of corrections | Student ledger review |
| Study organisation | Number of upcoming assignments/exams with due dates | Planner audit |
| Spending visibility | Manual/auto-imported records and budget-control usage | Local, opt-in pilot metrics |
| Reliability | Reminder delivery and parser failure rate by device/layout | Test matrix |
| Usability | Task completion and user-reported friction | Short pilot questionnaire |

Any future published impact claim should include sample size, dates, method and limitations.

## 8. Judging narrative

A concise narrative for judges:

1. **Problem:** students coordinate several recurring workflows from fragmented information.
2. **Campus insight:** schedule data is the common context connecting the academic day.
3. **Solution:** NextBell starts with the timetable and places attendance, tasks, spending and reminders around it.
4. **Technical depth:** college-aware timetable routing, on-device OCR and a deterministic layout-aware parser, plus local data stores and Android reminders.
5. **Practicality:** the current application works without an account or online backend; the browser companion is separately deployable.
6. **Honesty:** no cloud sync, no live Admin publishing and no unmeasured OCR-accuracy claim are presented as completed features.


## 9. AI-enabled academic support

The optional AI Study Coach extends the campus use case without changing the core problem framing. Students can request a first-principles explanation, a compact revision plan or a short self-check quiz for a topic they type. It is a learning aid, not an authoritative syllabus source, a faculty substitute or an exam-prediction engine.

The feature is deliberately separated from private student data. It does not automatically send college, roll number, timetable, attendance, tasks, bank alerts or expense records. Only the topic string and selected mode are sent after the user sees the data-use notice and checks consent. This is a narrow, demonstrable AI feature aligned with academic assistance, one of the campus domains named in the brief.

The Gemini Developer API free tier currently provides free input/output for Gemini 4 Hydrogen with limited quotas, but free-tier prompts may be used to improve Google's products. Do not describe free-tier usage as equivalent to paid-tier data-use terms or as a permanent zero-cost production guarantee.
