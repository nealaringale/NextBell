# NextBell AI 2.0 — Architecture

## Overview

NextBell AI 2.0 is a modular, privacy-preserving Android AI architecture built on **Firebase AI Logic** (`com.google.firebase:firebase-ai`) with **Firebase App Check** attestation. It separates UI rendering, conversation state, prompt versioning, student data access, deterministic schedule math, tool execution, and SDK transport into focused Java components under `com.nealaringale.nextbell.ai`.

## Components

1. **`NextBellAiConfig`** — Central configuration for model selection (`gemini-3.8-flash`), timeouts (`45s` chat / `60s` scan), sliding-window limits (`12` recent turns), tool-call hop limit (`5`), transient retry policy (`2` exponential backoff retries), and safety thresholds (`MEDIUM_AND_ABOVE`).
2. **`NextBellAiPrompts`** — Versioned (`nextbell-ai-v2.0`) system instructions defining NextBell AI's persona, deterministic tool-use requirements, non-fabrication rules, and prompt-injection defenses.
3. **`StudentContextProvider`** — Authorized, read-only adapter over `SharedPreferences("nextbell_profile")`, `CollegeScheduleData`, `TimetableData`, and `StudentPlannerStore`. Exposes only non-PII academic metadata (first name, college, division, batch/group), schedules, and Study desk items—never SMS messages, call logs, phone numbers, or expense records.
4. **`ScheduleCalculator`** — Deterministic date/time calculator for `findNextOrOngoing` (exact `minutesRemaining`) and `findFreeSlots` (breaks and gaps ≥ 15 minutes). The LLM never computes authoritative lecture times.
5. **`NextBellAiTools`** — Declares and executes 7 narrowly scoped `FunctionDeclaration` tools (`getStudentProfile`, `getTodaySchedule`, `getScheduleForDate`, `getNextClass`, `getFreeTimeSlots`, `getStudyPlannerItems`, `getApplicationHelp`) with argument validation and structured `UiCardPayload` extraction.
6. **`NextBellAiConversationStore`** — Local `SharedPreferences` multi-session persistence with sliding-window context compaction (recent turns verbatim + bounded digest of older turns) and full clear/delete controls.
7. **`NextBellAiEngine`** — Orchestrates network pre-checks (`ConnectivityManager`), duplicate-request protection, streaming via `ChatFutures.sendMessageStream` (`Publisher<GenerateContentResponse>`), multi-hop `FunctionCallPart` → `FunctionResponsePart` loops, `Subscription.cancel()`, and exponential backoff retries via a testable `AiModelGateway` abstraction.
8. **`NextBellAiErrorMapper`** — Maps offline, 400, 401/403 (App Check/Auth), 429 (quota), 500/503, timeout, safety-block, empty-response, and cancellation errors into actionable user messages and `retryable` flags.
9. **`NextBellAiActivity`** — Conversational Android UI matching NextBell's Slate, Porcelain, and Dusk themes with empty-state prompt suggestions, inline contextual cards, streaming updates, Stop/Copy/Regenerate/Retry actions, and session history management.
10. **`TimetableAiExtractor`** — Shares `NextBellAiConfig` and `NextBellAiErrorMapper` for multimodal PDF/image timetable scanning.

## AI Request Lifecycle

1. User submits a message in `NextBellAiActivity`.
2. `NextBellAiEngine` validates input length, checks network connectivity, and acquires the in-flight lock.
3. `NextBellAiConversationStore.buildWindowedContext` prepares up to 12 recent valid turns plus a compact summary of older turns.
4. `StudentContextProvider` injects local date, time, timezone, and academic profile metadata into `NextBellAiPrompts.systemInstruction`.
5. `FirebaseAiModelGateway` opens a `ChatFutures` stream (`gemini-3.8-flash`) with `NextBellAiTools.buildToolBundle()`.
6. If Gemini emits `FunctionCallPart`s, `NextBellAiTools.execute` runs deterministic local queries, captures any `UiCardPayload` (`NEXT_CLASS` or `DAY_SCHEDULE`), and sends `FunctionResponsePart`s back until a final text answer streams or `MAX_TOOL_HOPS` is reached.
7. Partial text streams progressively to the UI; completion persists the turn and optional inline card in `NextBellAiConversationStore`.

## Security & Privacy Architecture

- **Zero Embedded API Keys**: Calls route through Firebase AI Logic (`GenerativeBackend.googleAI()`); no Gemini Developer API key exists in Java, Gradle, resources, or Git.
- **App Check Enforcement**: `NextBellApplication` installs `PlayIntegrityAppCheckProviderFactory` in release builds and `DebugAppCheckProviderFactory` in debug builds.
- **Least-Privilege Context**: SMS (`RECEIVE_SMS`/`READ_SMS`), notification listener data, and `ExpenseStore` records are completely isolated from the AI layer.
- **Offline Resilience**: Core timetable, reminders, widgets, and Study desk operate 100% independently when offline or when AI quota is unavailable.

## Testing

Deterministic regression tests in `android/app/src/test/java/com/nealaringale/nextbell/NextBellAiTest.java` cover all 10 intelligence, tool-calling, time calculation, error handling, retry, compaction, cancellation, and prompt-injection scenarios using a fake `AiModelGateway`.
