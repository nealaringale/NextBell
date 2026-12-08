# NextBell local timetable import

The personal timetable importer reads a student-selected timetable document on the Android device. It combines bundled ML Kit OCR with deterministic parsing and a student review step. The original document is not uploaded to a server by this code.

## On-device pipeline

1. The student selects a PDF, JPG, PNG or WEBP file using Android's system document picker.
2. The app reads the selected document into memory. The current document-size limit is 12 MiB.
3. For PDFs, Android's built-in `PdfRenderer` rasterises up to 12 pages locally. The PDF is placed in a temporary app-cache file for rendering and removed in the cleanup path.
4. Images are decoded locally, with a maximum image side of 2,600 pixels.
5. Bundled ML Kit Text Recognition v2 models read Latin text. The bundled Devanagari recogniser is attempted by the text-position OCR path when the Latin pass reads very little text.
6. `TimetableGridParser` attempts to identify printed table rules, time-header cells, weekday labels, merged periods and internal subrows. It OCRs constrained cell crops rather than treating the page as one flat block of text.
7. When a ruled grid cannot be reconstructed, `TimetableAiService` can use a text-position parser for simpler layouts. A safety guard blocks that fallback when OCR suggests a multi-batch schedule whose grid positions were not verified.
8. The result is normalised and validated, displayed in an editable preview, checked for overlaps, and reviewed by the student.
9. Activation requires the student to confirm that each day, time and class was compared with the original.
10. The approved schedule is saved in app-private preferences and becomes the timetable source for Home, Week, attendance subject lists, class reminders, live status and the Android home-screen widget.

## OCR/runtime choice

**Runtime in this branch:** bundled ML Kit Text Recognition v2 (Latin and Devanagari) plus Android `PdfRenderer`. The bundled models are included with the application rather than requiring a first-use model download.

**Important naming clarification:** `TimetableAiService` is a legacy class name. The current source does not use a generative-AI model, Gemini, Firebase AI Logic, a remote OCR service or an HTTP inference endpoint. The implemented pipeline is ML Kit OCR and deterministic Java parsing/validation.

**Optional future model work:** Qwen3/Gemma/other small models are not included in the current app. A future semantic-cleanup model would need a device-memory, latency, privacy, battery and quality evaluation before inclusion. It must not replace deterministic validation or the student's review step.

## Grid parser behaviour

The grid parser uses bitmap luminance and detected line positions to identify candidate vertical/horizontal rules. It searches for time-range header cells, requires the expected period headers to be readable, identifies weekday rows, and uses cell boundaries to constrain OCR. It also attempts to separate printed inner rows for parallel groups and recognises common OCR confusion such as M1/MI.

Administrative headings such as revision and effective-date text are filtered from timetable cells. Vertically printed break labels in narrow columns are also filtered to reduce false class entries.

If geometry or batch resolution is not sufficiently clear, the parser can return no result. For likely parallel-batch documents, the service can block the unsafe text-position fallback rather than silently merging unrelated groups.

## Review and privacy

- The selected file is read locally by the app.
- The original document is not uploaded by the importer.
- The temporary PDF cache file is deleted in the extraction cleanup path.
- The approved schedule is stored in app-private local preferences.
- The user can edit/remove extracted entries and add missing classes.
- An explicit confirmation checkbox is required before activation.

## Supported inputs and limits

- PDF, JPG/JPEG, PNG and WEBP.
- Maximum selected document: 12 MiB.
- Maximum PDF pages: 12.
- Maximum decoded image side: 2,600 pixels.
- Latin OCR is primary; Devanagari recognition is a fallback for the text-position OCR path.
- Best suited to clear, straight-on, printed weekly timetable grids with legible time headers and weekday labels.

## Known limits

Low-resolution, skewed, rotated, handwritten, borderless or unusual timetable layouts may be rejected or misread. Complex merged cells and parallel batch lanes may require correction or an improved source scan.

A universal 99% accuracy claim is not supported by the current evidence. The repository does not yet contain a labelled image/PDF test corpus or dedicated visual-regression tests for `TimetableGridParser`. Physical-device testing across multiple colleges and image qualities is still required.

Date-specific cancellations, rotating A/B weeks, exam-only calendars and automatic timetable change detection are not included.


## Separate Google AI feature

The optional Study Coach is unrelated to timetable import. It uses Firebase AI Logic with Gemini 4 Hydrogen for a topic explicitly typed by the student, after consent. It does not receive the selected timetable file, OCR output, personal timetable or stored student data. See [Google services and AI Study Coach](hackathon/16-google-services-and-ai-study-coach.md).
