# NextBell local timetable import

The timetable importer is designed to work without an internet connection and does not send the selected document to a server.

## On-device pipeline

1. The student selects a PDF, JPG, PNG or WEBP file using Android's system document picker.
2. Android reads the selected file into app memory. The importer does not upload or permanently retain the original.
3. For PDFs, Android's built-in `PdfRenderer` rasterizes up to 12 timetable pages locally.
4. Bundled ML Kit Text Recognition models read Latin text. If the Latin pass finds very little text, the bundled Devanagari recognizer is tried for Hindi/Marathi headings.
5. A layout-aware parser first detects printed table rules, reads each time-header cell, detects weekday rows, and OCRs each timetable cell independently. It respects merged periods and splits internal batch lanes where the printed rules show separate rows. A text-position parser remains available for simpler non-parallel layouts.
6. Batch labels such as M1/M2/M3 and roll-number ranges are resolved against the student's selection. Common OCR confusion between M1 and MI is normalized. If a cell still contains multiple group labels, or a parallel-batch grid cannot be reconstructed, the importer refuses to build an unsafe timetable rather than silently assigning the merged text to one period.
7. NextBell validates time ranges, flags overlaps and presents an editable preview. Activation requires the student to confirm that each day, time and class was checked against the original.
8. The student corrects any uncertain cells and activates the timetable. The approved schedule is stored in the app's private local preferences.
8. Home, Week, attendance course lists, class reminders, live status and the Android home-screen widget read from the same timetable repository.

## AI/runtime choice

**Required runtime:** ML Kit bundled Text Recognition v2 (Latin and Devanagari), plus Android `PdfRenderer`. These models ship in the application package and are available immediately after installation. The bundled option is intentionally used instead of Play Services' unbundled OCR model so the first scan does not need a model download.

**Optional future LLM enhancement:** Qwen3 0.6B INT4 in LiteRT-LM is a candidate for semantic cleanup of OCR text, not for reading the timetable image directly. The current recommended artifact is `Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm` (328 MiB); its GPU path requires LiteRT-LM 0.19.0 or newer. Recent published benchmarks report peak resident memory around 1.9 GiB on a Pixel 8a for that export, despite its small file size. This makes it unsuitable as a mandatory runtime for broad Android compatibility. It should only be offered as an opt-in enhancement on memory-rich devices after a startup/RAM gate and device testing. On-device OCR plus the deterministic parser must remain the universal, no-download fallback. The optional model is not included in the current implementation.

**Other candidates evaluated:**
- [Gemma 3 270M IT](https://huggingface.co/litert-community/gemma-3-270m-it) has a roughly 304 MB Q8 LiteRT-LM artifact, but its model card still marks Android GPU acceleration as work in progress. It is a possible CPU-only experiment, not a cross-device production default.
- [PP-OCRv6 tiny](https://paddleocr.dev/benchmarks) is an interesting compact OCR alternative. Its published benchmark is on a 4-vCPU Intel Xeon, not Android; it does not prove lower memory use or better speed on budget phones. Replacing ML Kit would also add another inference runtime and more device-specific validation.
- [ML Kit bundled OCR](https://developers.google.com/ml-kit/vision/text-recognition/v2/android) is selected for the universal path because the Latin and Devanagari models are linked into the app at build time rather than downloaded on first use.

## Privacy and storage

- The PDF/image is processed in memory and, for PDF rendering only, a temporary cache file is removed after processing.
- No Gemini, Firebase AI Logic, HTTP inference endpoint, remote OCR or cloud-sync SDK is used by the Android importer.
- The Android application manifest does not request internet permission.
- Timetable, profile, attendance, tasks and expense data remain in Android app-private storage.
- The web dashboard uses browser localStorage and a same-origin service worker that precaches its static JS/CSS app shell on first load. It does not load the Firebase web SDK or upload records.
- Android and browser storage are separate. Use NextBell's JSON backup/export flow to move data manually; keep the exported file private.

## Supported inputs and known limits

- PDF, JPG, PNG and WEBP.
- PDFs with up to 12 pages; the current app-side document limit is 12 MB.
- Latin text is the primary OCR path; Devanagari is attempted as a fallback when Latin OCR reads very little.
- Common ruled weekly grids are handled with page-pixel geometry: printed column boundaries, horizontal row rules, merged periods and internal subrows are used to constrain OCR to individual cells.
- Parallel batch tables require the exact group and roll number when the page contains batch and roll-specific alternatives. For example, enter a batch and roll as "M2, 34" when that matches the timetable's legend.
- Low-resolution, skewed, handwritten, rotated, borderless or unusually laid-out tables may still be rejected or misread. A universal 99% accuracy rate is not claimed; the parser deliberately fails closed when key table geometry or batch selection cannot be verified.
- When a multi-batch grid cannot be reconstructed, the legacy text-position fallback is blocked for that input. The student can retry with the original PDF or a clearer, straight-on scan, or manually add a timetable only when the preview is genuinely verifiable.
- Date-specific cancellations, rotating A/B weeks, exam-only calendars and automatic timetable change detection are not included.

## Verification status

The grid-aware parser, batch/roll filtering, fail-closed handling and explicit review gate are implemented on the `hackathon` branch. The Android CI workflow for the latest branch revision passed unit tests, lint and both debug APK builds. This verifies compilation and existing automated tests; it does not establish an OCR accuracy percentage. The exact source scan still requires an on-device ML Kit extraction test, followed by a representative test set from multiple colleges, image qualities and layouts before broad release.
