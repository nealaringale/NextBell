# 06 — Timetable Import Engineering

## 1. Objective

The personal timetable importer allows a student to replace a bundled college schedule with a weekly schedule extracted from a document they select. Its design goal is not to claim perfect OCR. Its goal is to constrain OCR with the visible timetable layout, expose uncertainty to the student and avoid activating a schedule when a parallel-batch interpretation cannot be resolved safely.

The implementation is local to the Android device.

## 2. Supported input and bounds

| Input | Current handling |
|---|---|
| PDF | Android `PdfRenderer` rasterises pages locally |
| JPG / JPEG | Decoded to Android bitmap |
| PNG | Decoded to Android bitmap |
| WEBP | Decoded to Android bitmap |
| Maximum document size | 12 MiB (12 × 1024 × 1024 bytes) |
| Maximum PDF pages | 12 |
| Maximum image side | 2,600 pixels |

The app reads the selected URI through the Android document picker. For PDF rendering, a temporary file is written in the app cache and deleted in the extraction cleanup path. Image processing occurs in memory. The importer does not upload the selected document.

## 3. OCR runtime

The Android application bundles:
- `com.google.mlkit:text-recognition:16.0.1` — Latin text recognition.
- `com.google.mlkit:text-recognition-devanagari:16.0.1` — Devanagari recognition fallback.

Bundled models are included with the application, rather than relying on a first-use model download. The Devanagari fallback is attempted by the text-recognition path when the Latin pass returns very little text.

**No generative model is used to read or interpret the document.** The class name `TimetableAiService` is historical. Current extraction uses ML Kit OCR and deterministic Java parsing/validation. There is no Gemini, Firebase AI Logic, remote OCR or HTTP inference call in this branch.

## 4. Parsing pipeline

### Stage 1 — document intake

The import activity reads bytes from the selected URI and invokes `TimetableAiService.extract(...)`. The service checks the document size and supported MIME type. For PDFs, it limits the page count and renders pages through `PdfRenderer`. For images, it decodes a bitmap within the configured image-size bound.

### Stage 2 — grid detection

`TimetableGridParser.tryExtract(...)` attempts a conservative layout-aware pass on a printed, ruled timetable.

At a high level it:
1. samples bitmap pixel luminance;
2. finds likely vertical table rules and clusters nearby detections;
3. identifies the table's horizontal rules;
4. searches for a narrow band containing time-range headers;
5. requires the expected period headers to be detected before trusting the grid;
6. reads weekday labels in the day column;
7. uses cell boundaries and merged-cell rules to determine which time interval a cell occupies;
8. detects internal horizontal subrows when the printed cell is split into parallel groups;
9. OCRs individual cell crops rather than assigning all page text to the nearest time;
10. filters known administrative text and vertically printed break-label fragments;
11. identifies visible batch and roll-range markers.

The parser is intentionally conservative. It returns no grid result if it cannot establish sufficient table geometry/time-header evidence.

### Stage 3 — text-position fallback

When a ruled grid cannot be reconstructed, `TimetableAiService` can use OCR line positions to infer a conventional timetable layout. This can help with simpler layouts, but it is not safe for all parallel-batch tables.

A guard detects likely parallel-batch documents from the text result. If the grid parser fails and the page contains multiple day and batch markers, the service returns an error instead of using the nearest-text fallback that could collapse distinct groups.

### Stage 4 — normalisation and validation

`validateAndNormalize(...)` normalises the parsed entry fields before the result is returned to the UI. Important fields include:
- day;
- start and end time;
- subject;
- code;
- teacher;
- room;
- batch/audience;
- class kind;
- confidence/source metadata where present.

Invalid or missing values produce validation errors rather than being treated as confirmed schedule facts.

### Stage 5 — editable review

`TimetableImportActivity` displays the result as a list of day/time/class entries. The student can:
- edit an extracted entry;
- remove an entry;
- add a missing class manually;
- inspect overlap warnings;
- confirm that every day, time and class was compared with the original timetable.

If the batch/roll selector changes after extraction, the activation gate requires the student to run extraction again so the selected group matches the preview.

### Stage 6 — activation

After explicit confirmation, the app validates and saves the schedule with `CustomTimetableStore.save(...)`. The store writes the approved JSON and profile metadata to app-private SharedPreferences and marks the profile as custom. `TimetableRepository` then returns the custom schedule to Home, Week, attendance course lists, reminders, live status and the widget.

## 5. Parallel batches and roll-number groups

Parallel practical/tutorial cells are a major source of timetable OCR mistakes. The parser attempts to split internal table subrows and identify labels such as M1/M2/M3. It normalises common OCR confusion in which “M1” may be read as “MI”.

Some timetable structures use roll ranges rather than letter/number batch labels. Visible forms such as ranges and “onwards” labels are detected where supported.

If multiple group markers remain merged inside one OCR result, the entry is not silently activated. The student may need to provide their exact batch/roll selection and retry with the original PDF or a clearer scan.

For the NMIET timetable shown in the project demonstration, the legend maps:
- M1: rolls 1–25
- M2: rolls 26–50
- M3: rolls 51–74

Those values are specific to that supplied sheet and should not be assumed for another institution.

## 6. Failure handling

The importer can fail or require correction when:
- the image is low resolution;
- the page is skewed or rotated;
- the table has no visible rules;
- handwriting is used;
- time headers cannot be read consistently;
- merged cells are more complex than the parser can infer;
- parallel batch labels are lost or merged by OCR;
- the selected file is corrupt, oversized or unsupported.

The user should retry with the original PDF or a clear, straight-on image containing the entire timetable. The preview must always be compared with the source before activation.

## 7. Security and privacy of extraction

- Document selection uses Android's system document picker.
- The original timetable is processed locally and not sent to a remote server by this code.
- The importer does not retain the original file after processing.
- The approved extracted schedule is retained locally because it is the student's operational timetable.
- The Android manifest requests Internet permission for the separate, optional AI Study Coach. The timetable import code itself does not use network access and processes the document locally.

## 8. Known gaps and next validation work

The current implementation has not established a universal accuracy percentage. It should not be described as “99% accurate” or “guaranteed for every timetable”.

Required engineering work before broad release:
1. Add a labelled test corpus containing representative PDF and image layouts.
2. Add unit/instrumented tests for time-header recognition, merged periods, vertical/horizontal rules, row/column orientation and batch splitting.
3. Measure exact-field precision/recall for day, time, subject, room and batch—not only text OCR.
4. Test on low-, mid- and high-end Android devices.
5. Test skew, blur, compression, multi-page PDFs and mixed-language pages.
6. Add a structured extraction audit/export mode to compare parsed output against the original.
7. Consider a fallback manual timetable grid when a layout is unsupported.

The current CI validates compilation, lint and existing unit tests; it does not run a physical-device OCR benchmark or prove the accuracy of a particular uploaded timetable.


## Scope boundary: AI Study Coach

The optional Study Coach is a separate feature. It uses Firebase AI Logic only after a student manually enters an academic topic and explicitly consents. It does not read, upload or process timetable documents. The timetable importer remains entirely on-device.
