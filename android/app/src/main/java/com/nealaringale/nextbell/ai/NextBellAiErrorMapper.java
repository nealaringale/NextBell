package com.nealaringale.nextbell.ai;

import org.json.JSONException;

import java.io.InterruptedIOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeoutException;

/**
 * Classifies Gemini / Firebase AI Logic / App Check / file / network errors into actionable,
 * student-friendly messages suitable for a public-facing app.
 */
public final class NextBellAiErrorMapper {

    public enum ErrorType {
        NO_INTERNET,
        FIREBASE_NOT_CONFIGURED,
        AI_LOGIC_DISABLED,
        APP_CHECK_UNAUTHORIZED,
        AUTH_OR_APP_CHECK,
        INVALID_BACKEND,
        UNSUPPORTED_MODEL,
        QUOTA_EXHAUSTED,
        RATE_LIMIT,
        SERVER_UNAVAILABLE,
        TIMEOUT,
        SAFETY_BLOCKED,
        BAD_REQUEST,
        REQUEST_TOO_LARGE,
        UNSUPPORTED_FILE,
        OVERSIZED_FILE,
        EMPTY_RESPONSE,
        INVALID_JSON,
        CANCELLED,
        UNKNOWN
    }

    public static final class MappedError {
        public final ErrorType type;
        public final String userMessage;
        public final boolean retryable;

        public MappedError(ErrorType type, String userMessage, boolean retryable) {
            this.type = type;
            this.userMessage = userMessage;
            this.retryable = retryable;
        }
    }

    private NextBellAiErrorMapper() {}

    public static MappedError map(Throwable throwable, boolean hasInternet) {
        if (!hasInternet) {
            return new MappedError(
                    ErrorType.NO_INTERNET,
                    "You appear to be offline. Reconnect to the internet and try again.",
                    true
            );
        }
        if (throwable == null) {
            return new MappedError(
                    ErrorType.UNKNOWN,
                    "Something went wrong while reading your timetable. Please try again.",
                    true
            );
        }

        if (isCause(throwable, CancellationException.class)) {
            return new MappedError(ErrorType.CANCELLED, "Generation stopped.", false);
        }
        if (isCause(throwable, TimeoutException.class)
                || isCause(throwable, SocketTimeoutException.class)
                || isCause(throwable, InterruptedIOException.class)
                || hasClassName(throwable, "RequestTimeoutException")) {
            return new MappedError(
                    ErrorType.TIMEOUT,
                    "The scan took too long to respond. Check your connection and try again.",
                    true
            );
        }
        if (isCause(throwable, UnknownHostException.class)
                || isCause(throwable, ConnectException.class)
                || isCause(throwable, NoRouteToHostException.class)) {
            return new MappedError(
                    ErrorType.NO_INTERNET,
                    "Unable to reach NextBell's AI scanning service. Check your internet connection and try again.",
                    true
            );
        }
        if (isCause(throwable, JSONException.class)) {
            return new MappedError(
                    ErrorType.INVALID_JSON,
                    "Could not read a valid timetable structure from this scan. Try a clearer photo or the original PDF.",
                    false
            );
        }

        String combined = collectMessages(throwable).toLowerCase(Locale.ENGLISH);

        if (combined.contains("firebaseapp") || combined.contains("not configured")
                || combined.contains("google-services") || combined.contains("not initialized")) {
            return new MappedError(
                    ErrorType.FIREBASE_NOT_CONFIGURED,
                    "AI timetable scanning is not enabled in this build of NextBell.",
                    false
            );
        }

        // App Check errors must be detected before generic Firebase endpoint/service checks.
        // Firebase AI Logic requests all pass through firebasevertexai.googleapis.com, so
        // the hostname by itself does NOT mean that the API is disabled.
        if (combined.contains("firebase app check")
                || combined.contains("app check token")
                || combined.contains("appcheck")
                || combined.contains("app_check")
                || combined.contains("must enforce firebase app check")
                || combined.contains("attestation")) {
            return new MappedError(
                    ErrorType.APP_CHECK_UNAUTHORIZED,
                    "Firebase App Check rejected this app build. For a debug APK, register the DebugAppCheckProvider token shown in Android Logcat. For a release APK, verify the Play Integrity registration and signing certificate.",
                    false
            );
        }

        if (hasClassName(throwable, "ServiceDisabledException")
                || combined.contains("api has not been used")
                || combined.contains("is disabled")
                || combined.contains("service_disabled")
                || (combined.contains("ai logic") && combined.contains("disabled"))) {
            return new MappedError(
                    ErrorType.AI_LOGIC_DISABLED,
                    "Firebase AI Logic or the Gemini Developer API is disabled in the Firebase project. Enable both APIs in Firebase Console → AI Services → AI Logic.",
                    false
            );
        }

        if (hasClassName(throwable, "InvalidAPIKeyException")
                || hasClassName(throwable, "APINotConfiguredException")
                || hasClassName(throwable, "InvalidLocationException")
                || hasClassName(throwable, "UnsupportedUserLocationException")
                || combined.contains("api key not valid")
                || combined.contains("api_key_invalid")
                || combined.contains("generativebackend")
                || combined.contains("invalid backend")
                || combined.contains("project_not_found")) {
            return new MappedError(
                    ErrorType.INVALID_BACKEND,
                    "AI timetable scanning is temporarily misconfigured. Please update NextBell or try again later.",
                    false
            );
        }

        if (hasClassName(throwable, "PermissionMissingException")
                || combined.contains("403")
                || combined.contains("unauthorized")
                || combined.contains("permission_denied")) {
            return new MappedError(
                    ErrorType.AUTH_OR_APP_CHECK,
                    "This NextBell app build is not authorized to use AI scanning right now.",
                    false
            );
        }

        if (combined.contains("404") || combined.contains("not_found")
                || (combined.contains("model") && (combined.contains("not found")
                || combined.contains("unsupported")
                || combined.contains("deprecated")
                || combined.contains("not available")
                || combined.contains("does not exist")))) {
            return new MappedError(
                    ErrorType.UNSUPPORTED_MODEL,
                    "AI timetable scanning needs an app update because the current model is unavailable.",
                    false
            );
        }

        if (combined.contains("413") || combined.contains("payload too large")
                || combined.contains("request entity too large")
                || combined.contains("request size exceeds")) {
            return new MappedError(
                    ErrorType.REQUEST_TOO_LARGE,
                    "The timetable file is too large for one Gemini request. Try a cropped photo or split the PDF into smaller parts.",
                    false
            );
        }

        // Rate limiting (HTTP 429) is transient and retryable; pure quota/billing exhaustion is distinct.
        if (combined.contains("429") || combined.contains("too many requests")
                || combined.contains("rate limit") || combined.contains("resource_exhausted")) {
            return new MappedError(
                    ErrorType.RATE_LIMIT,
                    "Too many requests right now. Please wait a few seconds and try again.",
                    true
            );
        }

        if (hasClassName(throwable, "QuotaExceededException")
                || combined.contains("quota") || combined.contains("billing")) {
            return new MappedError(
                    ErrorType.QUOTA_EXHAUSTED,
                    "NextBell AI scanning is temporarily at capacity. Try again later or import a CSV/TXT timetable.",
                    false
            );
        }

        if (hasClassName(throwable, "ServerException")
                || combined.contains("503") || combined.contains("500")
                || combined.contains("unavailable") || combined.contains("overloaded")
                || combined.contains("internal error")) {
            return new MappedError(
                    ErrorType.SERVER_UNAVAILABLE,
                    "The AI scanning service is temporarily busy. Please try again in a few seconds.",
                    true
            );
        }

        if (hasClassName(throwable, "ContentBlockedException")
                || hasClassName(throwable, "PromptBlockedException")
                || hasClassName(throwable, "ResponseStoppedException")
                || combined.contains("safety") || combined.contains("blocked")
                || combined.contains("recitation") || combined.contains("prohibited")) {
            return new MappedError(
                    ErrorType.SAFETY_BLOCKED,
                    "This document could not be processed by the AI filter. Try cropping closely to the timetable grid.",
                    false
            );
        }

        if (combined.contains("400") || combined.contains("invalid_argument")) {
            return new MappedError(
                    ErrorType.BAD_REQUEST,
                    "That file couldn't be processed. Try a smaller or clearer PDF, JPG, PNG, or WEBP.",
                    false
            );
        }

        if (combined.contains("empty response") || combined.contains("no text")
                || combined.contains("empty gemini response")) {
            return new MappedError(
                    ErrorType.EMPTY_RESPONSE,
                    "No timetable data was returned. Try a clearer image or the original PDF.",
                    true
            );
        }

        return new MappedError(
                ErrorType.UNKNOWN,
                "Could not complete the timetable scan right now. Please try again.",
                true
        );
    }

    private static boolean isCause(Throwable t, Class<? extends Throwable> type) {
        Throwable cur = t;
        int depth = 0;
        while (cur != null && depth < 10) {
            if (type.isInstance(cur)) return true;
            cur = cur.getCause();
            depth++;
        }
        return false;
    }

    private static boolean hasClassName(Throwable t, String simpleName) {
        Throwable cur = t;
        int depth = 0;
        while (cur != null && depth < 10) {
            if (simpleName.equals(cur.getClass().getSimpleName())) return true;
            cur = cur.getCause();
            depth++;
        }
        return false;
    }

    private static String collectMessages(Throwable t) {
        StringBuilder sb = new StringBuilder();
        Throwable cur = t;
        int depth = 0;
        while (cur != null && depth < 8) {
            sb.append(cur.getClass().getSimpleName()).append(':');
            if (cur.getMessage() != null) sb.append(cur.getMessage()).append(' ');
            cur = cur.getCause();
            depth++;
        }
        return sb.toString();
    }
}
