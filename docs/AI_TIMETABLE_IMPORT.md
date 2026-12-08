# NextBell local timetable import

The timetable importer is designed to work without an internet connection and does not send the selected document to a server.

## On-device pipeline

1. The student selects a PDF, JPG, PNG or WEBP file using Android's system document picker.
2. Android reads the selected file into app memory. The importer does not upload or permanently retain the original.
3. For PDFs, Android's built-in `PdfRenderer` rasterizes up to 12 timetable pages locally.
4. Bundled ML Kit Text Recognition models read Latin text. If the Latin pass finds very little text, the bundled Devanagari recognizer is tried for Hindi/Marathi headings.
5. A local Java parser uses weekday labels, time labels and their page coordinates to infer a weekly grid. It also recognizes rows where day and time range appear together.
6. NextBell validates the inferred fields, flags overlaps and presents an editable preview.
7. The student corrects uncertain cells and activates the timetable. The approved schedule is stored in the app's private local preferences.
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
- Common weekly grids with weekdays as columns or rows are handled by geometry-based heuristics.
- Complex merged cells, rotated pages, handwritten entries, unusual layouts and parallel batches can still be misread. OCR confidence is a review aid, not a guarantee.
- If the parser cannot infer a safe timetable, it shows the text detected locally and the user can add entries manually.
- Date-specific cancellations, rotating A/B weeks, exam-only calendars and automatic timetable change detection are not included.

## Verification status

The source has been updated to use bundled on-device OCR and a deterministic parser. GitHub Actions is rebuilding the hackathon branch after a compiler issue in the first local conversion was corrected. Real-world extraction still needs to be tested against timetables from multiple colleges, image qualities and layouts on physical devices before broad release.
