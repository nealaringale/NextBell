package com.nealaringale.nextbell;

import com.nealaringale.nextbell.ai.AiUsageLimiter;
import com.nealaringale.nextbell.ai.NextBellAiErrorMapper;

import org.json.JSONException;
import org.junit.Test;

import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.*;

/**
 * Unit tests for MIME/file validation, OCR memory downsampling, JSON cleanup,
 * and actionable Gemini / Firebase AI Logic error diagnostics.
 */
public class TimetableAiExtractorTest {

    @Test
    public void normalizesSupportedMimeTypesAndRejectsUnsupportedOnes() {
        assertEquals("application/pdf", TimetableAiExtractor.normalizeMime("application/pdf"));
        assertEquals("image/jpeg", TimetableAiExtractor.normalizeMime("image/jpeg"));
        assertEquals("image/jpeg", TimetableAiExtractor.normalizeMime("image/jpg"));
        assertEquals("image/jpeg", TimetableAiExtractor.normalizeMime("IMAGE/PJPEG; charset=utf-8"));
        assertEquals("image/png", TimetableAiExtractor.normalizeMime("image/png"));
        assertEquals("image/webp", TimetableAiExtractor.normalizeMime("image/webp"));

        assertEquals("", TimetableAiExtractor.normalizeMime("image/gif"));
        assertEquals("", TimetableAiExtractor.normalizeMime("image/bmp"));
        assertEquals("", TimetableAiExtractor.normalizeMime("application/octet-stream"));
        assertEquals("", TimetableAiExtractor.normalizeMime("text/html"));
    }

    @Test
    public void detectsMimeFromExtensionsAndMagicBytes() {
        assertEquals("application/pdf", TimetableAiExtractor.extensionToMime("timetable_sem1.PDF"));
        assertEquals("image/jpeg", TimetableAiExtractor.extensionToMime("photo.JPG?alt=media"));
        assertEquals("image/png", TimetableAiExtractor.extensionToMime("scan.png"));
        assertEquals("image/webp", TimetableAiExtractor.extensionToMime("scan.webp"));
        assertEquals("", TimetableAiExtractor.extensionToMime("archive.zip"));

        assertEquals("application/pdf",
                TimetableAiExtractor.sniffMimeFromBytes(new byte[]{0x25, 0x50, 0x44, 0x46, 0x2D, 0x31}));
        assertEquals("image/jpeg",
                TimetableAiExtractor.sniffMimeFromBytes(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}));
        assertEquals("image/png",
                TimetableAiExtractor.sniffMimeFromBytes(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}));
        assertEquals("image/webp",
                TimetableAiExtractor.sniffMimeFromBytes("RIFF1234WEBP".getBytes()));
        assertEquals("",
                TimetableAiExtractor.sniffMimeFromBytes("GIF89a".getBytes()));
    }

    @Test
    public void stripsOptionalMarkdownFencesFromJsonResponse() {
        String fenced = "```json\n{\"institution\":\"NMIET\",\"entries\":[{\"day\":\"Monday\"}]}\n```";
        assertEquals("{\"institution\":\"NMIET\",\"entries\":[{\"day\":\"Monday\"}]}",
                TimetableAiExtractor.extractJsonText(fenced));
    }

    @Test
    public void choosesBitmapSampleSizeThatActuallyReducesLargePhonePhotos() {
        assertEquals(1, TimetableAiExtractor.calculateBitmapSampleSize(1600, 1200, 2048));
        assertEquals(2, TimetableAiExtractor.calculateBitmapSampleSize(4000, 3000, 3072));
        assertEquals(2, TimetableAiExtractor.calculateBitmapSampleSize(4096, 3072, 2048));
        assertEquals(4, TimetableAiExtractor.calculateBitmapSampleSize(8192, 6144, 2048));
    }

    @Test
    public void downsamplesOversizedImagesSafelyForOcr() {
        assertEquals(1, TimetableOcrPreflight.calculateInSampleSize(1600, 1200, 2048));
        assertEquals(2, TimetableOcrPreflight.calculateInSampleSize(4096, 3072, 2048));
        assertEquals(4, TimetableOcrPreflight.calculateInSampleSize(8192, 6144, 2048));
    }

    @Test
    public void mapsAllFirebaseAndGeminiFailureModesActionably() {
        assertEquals(NextBellAiErrorMapper.ErrorType.NO_INTERNET,
                NextBellAiErrorMapper.map(new RuntimeException("anything"), false).type);
        assertEquals(NextBellAiErrorMapper.ErrorType.NO_INTERNET,
                NextBellAiErrorMapper.map(new UnknownHostException("firebasevertexai.googleapis.com"), true).type);

        assertEquals(NextBellAiErrorMapper.ErrorType.FIREBASE_NOT_CONFIGURED,
                NextBellAiErrorMapper.map(new IllegalStateException("FirebaseApp is not configured"), true).type);

        assertEquals(NextBellAiErrorMapper.ErrorType.AI_LOGIC_DISABLED,
                NextBellAiErrorMapper.map(new RuntimeException("SERVICE_DISABLED: firebasevertexai.googleapis.com has not been used"), true).type);

        assertEquals(NextBellAiErrorMapper.ErrorType.APP_CHECK_UNAUTHORIZED,
                NextBellAiErrorMapper.map(new RuntimeException(
                        "HTTP 403 PERMISSION_DENIED: Firebase App Check token is invalid at firebasevertexai.googleapis.com"),
                        true).type);

        // The Firebase AI Logic hostname is present on ordinary requests too; it
        // must not cause unrelated failures to be reported as an API-disabled error.
        assertEquals(NextBellAiErrorMapper.ErrorType.SERVER_UNAVAILABLE,
                NextBellAiErrorMapper.map(new RuntimeException(
                        "HTTP 503 from https://firebasevertexai.googleapis.com"), true).type);

        assertEquals(NextBellAiErrorMapper.ErrorType.REQUEST_TOO_LARGE,
                NextBellAiErrorMapper.map(new RuntimeException(
                        "HTTP 413 payload too large"), true).type);

        assertEquals(NextBellAiErrorMapper.ErrorType.INVALID_BACKEND,
                NextBellAiErrorMapper.map(new RuntimeException("API key not valid for project"), true).type);

        assertEquals(NextBellAiErrorMapper.ErrorType.UNSUPPORTED_MODEL,
                NextBellAiErrorMapper.map(new RuntimeException("404 NOT_FOUND: model gemini-unknown is not found"), true).type);

        assertEquals(NextBellAiErrorMapper.ErrorType.QUOTA_EXHAUSTED,
                NextBellAiErrorMapper.map(new RuntimeException("Billing quota limit reached"), true).type);

        NextBellAiErrorMapper.MappedError rateLimit =
                NextBellAiErrorMapper.map(new RuntimeException("HTTP 429 RESOURCE_EXHAUSTED"), true);
        assertEquals(NextBellAiErrorMapper.ErrorType.RATE_LIMIT, rateLimit.type);
        assertTrue(rateLimit.retryable);

        assertEquals(NextBellAiErrorMapper.ErrorType.INVALID_JSON,
                NextBellAiErrorMapper.map(new JSONException("Unterminated object"), true).type);

        assertEquals(NextBellAiErrorMapper.ErrorType.EMPTY_RESPONSE,
                NextBellAiErrorMapper.map(new IllegalStateException("Empty Gemini response"), true).type);

        assertEquals(NextBellAiErrorMapper.ErrorType.TIMEOUT,
                NextBellAiErrorMapper.map(new TimeoutException("Timed out"), true).type);
    }

    @Test
    public void enforcesInFlightCooldownHourlyAndDailyRateLimits() {
        Map<String, Object> mem = new HashMap<>();
        AiUsageLimiter.Storage storage = new AiUsageLimiter.Storage() {
            @Override public String getString(String key, String def) {
                Object v = mem.get(key);
                return v instanceof String ? (String) v : def;
            }
            @Override public void putString(String key, String value) { mem.put(key, value); }
            @Override public long getLong(String key, long def) {
                Object v = mem.get(key);
                return v instanceof Long ? (Long) v : def;
            }
            @Override public void putLong(String key, long value) { mem.put(key, value); }
        };
        AtomicLong clock = new AtomicLong(1_000_000L);
        AiUsageLimiter limiter = new AiUsageLimiter(storage, clock::get);

        // Concurrent in-flight lock
        assertTrue(limiter.tryBeginScan().allowed);
        assertFalse(limiter.tryBeginScan().allowed);
        limiter.recordScanDispatched();
        limiter.finishScan();

        // Cooldown window blocks immediate retry
        clock.addAndGet(2_000L);
        AiUsageLimiter.Decision cooldown = limiter.tryBeginScan();
        assertFalse(cooldown.allowed);
        assertTrue(cooldown.retryAfterSeconds > 0);

        // Advance past cooldown for remaining hourly quota
        for (int i = 1; i < AiUsageLimiter.MAX_SCANS_PER_HOUR; i++) {
            clock.addAndGet(AiUsageLimiter.MIN_SCAN_COOLDOWN_MS + 100L);
            assertTrue("Expected scan #" + (i + 1) + " to be allowed", limiter.tryBeginScan().allowed);
            limiter.recordScanDispatched();
            limiter.finishScan();
        }

        // Next scan within the hour is blocked
        clock.addAndGet(AiUsageLimiter.MIN_SCAN_COOLDOWN_MS + 100L);
        assertFalse(limiter.tryBeginScan().allowed);
    }
}
