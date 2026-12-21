package com.nealaringale.nextbell.ai;

import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.HarmBlockMethod;
import com.google.firebase.ai.type.HarmBlockThreshold;
import com.google.firebase.ai.type.HarmCategory;
import com.google.firebase.ai.type.RequestOptions;
import com.google.firebase.ai.type.SafetySetting;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Central configuration for NextBell AI (Firebase AI Logic + Gemini Developer API).
 * Keeps model identifiers, timeouts, retry limits, and safety thresholds in one place.
 */
public final class NextBellAiConfig {
    /**
     * Current 2026 Firebase AI Logic general-purpose flash model:
     * low latency, multi-turn chat, structured output, multimodal, and function calling.
     */
    public static final String MODEL_ID = "gemini-3.8-flash";

    public static final long CHAT_TIMEOUT_MS = 45_000L;
    public static final long SCAN_TIMEOUT_MS = 60_000L;

    public static final int MAX_RECENT_TURNS = 12;
    public static final int MAX_SUMMARY_CHARS = 900;
    public static final int MAX_TOOL_HOPS = 5;
    public static final int MAX_TRANSIENT_RETRIES = 2;
    public static final long INITIAL_RETRY_BACKOFF_MS = 900L;
    public static final int MAX_CHAT_OUTPUT_TOKENS = 1400;
    public static final int MAX_USER_MESSAGE_CHARS = 2000;

    private NextBellAiConfig() {}

    public static GenerationConfig chatGenerationConfig() {
        GenerationConfig.Builder builder = new GenerationConfig.Builder();
        builder.temperature = 0.45f;
        builder.topP = 0.9f;
        builder.maxOutputTokens = MAX_CHAT_OUTPUT_TOKENS;
        return builder.build();
    }

    public static RequestOptions chatRequestOptions() {
        return new RequestOptions(CHAT_TIMEOUT_MS);
    }

    public static RequestOptions scanRequestOptions() {
        return new RequestOptions(SCAN_TIMEOUT_MS);
    }

    public static List<SafetySetting> defaultSafetySettings() {
        return Collections.unmodifiableList(Arrays.asList(
                new SafetySetting(HarmCategory.HARASSMENT, HarmBlockThreshold.MEDIUM_AND_ABOVE, HarmBlockMethod.SEVERITY),
                new SafetySetting(HarmCategory.HATE_SPEECH, HarmBlockThreshold.MEDIUM_AND_ABOVE, HarmBlockMethod.SEVERITY),
                new SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, HarmBlockThreshold.MEDIUM_AND_ABOVE, HarmBlockMethod.SEVERITY),
                new SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.MEDIUM_AND_ABOVE, HarmBlockMethod.SEVERITY)
        ));
    }
}
