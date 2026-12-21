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
 * Classifies Gemini / Firebase AI Logic / App Check / file / network errors into actionable user states.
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
                    "Something went wrong while contacting Gemini. Please try again.",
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
                    "Gemini took too long to respond. Check your connection and try again.",
                    true
            );
        }
        if (isCause(throwable, UnknownHostException.class)
                || isCause(throwable, ConnectException.class)
                || isCause(throwable, NoRouteToHostException.class)) {
            return new MappedError(
                    ErrorType.NO_INTERNET,
                    "Unable to reach Firebase AI Logic. Check your internet connection and try again.",
                    true
            );
        }
        if (isCause(throwable, JSONException.class)) {
            return new MappedError(
                    ErrorType.INVALID_JSON,
                    "Gemini returned malformed timetable JSON. Please retry or use a clearer PDF/photo.",
                    false
            );
        }

        String combined = collectMessages(throwable).toLowerCase(Locale.ENGLISH);

        if (combined.contains("firebaseapp") || combined.contains("not configured")
                || combined.contains("google-services") || combined.contains("not initialized")) {
            return new MappedError(
                    ErrorType.FIREBASE_NOT_CONFIGURED,
                    "Firebase is not configured in this build. Verify google-services.json and Firebase initialization.",
                    false
            );
        }

        if (hasClassName(throwable, "ServiceDisabledException")
                || combined.contains("api has not been used")
                || combined.contains("is disabled")
                || combined.contains("service_disabled")
                || combined.contains("firebasevertexai.googleapis.com")
                || combined.contains("firebaseai.googleapis.com")
                || combined.contains("ai logic") && combined.contains("disabled")) {
            return new MappedError(
                    ErrorType.AI_LOGIC_DISABLED,
                    "Firebase AI Logic is not enabled for this Firebase project. Enable AI Logic with the Gemini Developer API backend in Firebase Console.",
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
                    "Invalid Firebase AI backend or project configuration. Verify Gemini Developer API setup and google-services.json.",
                    false
            );
        }

        if (combined.contains("app check") || combined.contains("appcheck")
                || combined.contains("attestation")
                || combined.contains("401")
                || combined.contains("unauthenticated")) {
            return new MappedError(
                    ErrorType.APP_CHECK_UNAUTHORIZED,
                    "Firebase App Check rejected this request (401/App Check). Register this debug device token or verify Play Integrity in Firebase Console.",
                    false
            );
        }

        if (hasClassName(throwable, "PermissionMissingException")
                || combined.contains("403")
                || combined.contains("unauthorized")
                || combined.contains("permission_denied")) {
            return new MappedError(
                    ErrorType.AUTH_OR_APP_CHECK,
                    "Request unauthorized (403). Check Firebase AI Logic permissions and App Check configuration for this build.",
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
                    "The configured Gemini model (" + NextBellAiConfig.MODEL_ID
                            + ") is unavailable or unsupported on this backend.",
                    false
            );
        }

        // Rate limiting (HTTP 429) is transient and retryable; pure quota/billing exhaustion is distinct.
        if (combined.contains("429") || combined.contains("too many requests")
                || combined.contains("rate limit") || combined.contains("resource_exhausted")) {
            return new MappedError(
                    ErrorType.RATE_LIMIT,
                    "Gemini rate limit reached right now (429). Wait a moment and try again.",
                    true
            );
        }

        if (hasClassName(throwable, "QuotaExceededException")
                || combined.contains("quota") || combined.contains("billing")) {
            return new MappedError(
                    ErrorType.QUOTA_EXHAUSTED,
                    "Gemini API quota or billing limit reached for this Firebase project. Check quota in Firebase Console.",
                    false
            );
        }

        if (hasClassName(throwable, "ServerException")
                || combined.contains("503") || combined.contains("500")
                || combined.contains("unavailable") || combined.contains("overloaded")
                || combined.contains("internal error")) {
            return new MappedError(
                    ErrorType.SERVER_UNAVAILABLE,
                    "The Gemini service is temporarily busy. Please try again in a few seconds.",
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
                    "The request could not be completed because it triggered a content safety or recitation filter.",
                    false
            );
        }

        if (combined.contains("400") || combined.contains("invalid_argument")) {
            return new MappedError(
                    ErrorType.BAD_REQUEST,
                    "Gemini could not process this request (400). Try a smaller or clearer timetable file.",
                    false
            );
        }

        if (combined.contains("empty response") || combined.contains("no text")
                || combined.contains("empty gemini response")) {
            return new MappedError(
                    ErrorType.EMPTY_RESPONSE,
                    "Gemini returned an empty response. Try a clearer image or the original PDF.",
                    true
            );
        }

        return new MappedError(
                ErrorType.UNKNOWN,
                "Gemini couldn't complete that request right now. Please try again.",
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
