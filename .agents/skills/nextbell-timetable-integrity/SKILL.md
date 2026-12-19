---
name: nextbell-timetable-integrity
description: Safely edits, imports, validates, and tests NextBell college timetable data, divisions, practical batches, schedule routing, attendance keys, reminders, and widgets. Use whenever timetable data or class scheduling changes.
---

# NextBell Timetable Integrity

Timetable accuracy is a safety-critical product requirement: an incorrect slot can cause a student to miss a class or receive a misleading reminder.

## Sources of truth

- Existing NMIET Division B behaviour is represented by `TimetableData.java` and its existing regression tests.
- `FirstYearTimetableData.java` contains NMIET First Year division datasets and batch routing.
- `DyPatilTimetableData.java` contains D. Y. Patil Institute of Technology, Pimpri schedule data.
- College routing is handled through `CollegeCatalog.java` and `CollegeScheduleData.java`.
- Files under `docs/timetables/` are source catalogues/transcriptions. They are not a live schedule source until explicitly normalized, checked, and integrated.
- The official effective date/revision, exact cell text, room/faculty labels, roll range, and subgroup audience must be preserved from the source.

## Rules for importing or editing

1. Identify the college, academic year, semester, division, effective date, revision, weekday, and practical subgroup.
2. Convert every source cell to an exact time-bounded event. Preserve breaks, library/tutorial periods, merged cells, practical blocks, common lectures, and roll-range splits.
3. Never infer a missing room, faculty name, group boundary, class duration, or blank/merged cell.
4. Do not expand faculty abbreviations into guessed full names.
5. Keep source transcription separate from normalized runtime events.
6. Do not enable a newly imported division for Home, Week, Attendance, widget, live status, or reminders until validation is complete.
7. Compare a re-supplied source sheet with existing runtime data before replacing anything. In particular, preserve Division B compatibility unless a deliberate, validated migration is requested.
8. Respect college-specific practical group semantics: NMIET groups can be derived only from verified published roll ranges; DYP practical groups must remain explicitly selected when the source does not provide roll-number ranges.
9. Keep date/time handling consistent with the app's IST timetable assumptions and verify week boundaries, holidays, and effective-date transitions.
10. Validate sorted non-overlapping slots and ensure each target student receives only their own division/batch events.

## Required regression coverage

Update or add focused tests for:
- representative cells from each weekday;
- every new division and practical group;
- minimum/maximum roll-number boundaries and just-outside values;
- shared lectures versus subgroup-only practicals;
- breaks and adjacent class boundaries;
- unknown college/division/group handling;
- attendance meeting-key stability;
- Home/Week/live-status/reminder/widget routing;
- Division B equivalence before and after the change.

Relevant existing suites include `TimetableDataTest`, `FirstYearTimetableDataTest`, `CollegeTimetableDataTest`, and `DyPatilTimetableDataTest`.

## Completion gate

Do not call timetable work complete until source-to-runtime mappings are reviewed, tests pass, and any remaining ambiguity is clearly identified. Accuracy takes priority over filling every slot.
