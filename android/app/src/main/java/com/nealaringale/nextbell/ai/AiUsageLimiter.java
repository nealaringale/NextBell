package com.nealaringale.nextbell.ai;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Central client-side rate limiter and abuse guard for NextBell's shared Firebase AI Logic backend.
 * Protects central Gemini quota against double-taps, tight retry loops, and excessive per-device bursts.
 */
public final class AiUsageLimiter {
    public static final long MIN_SCAN_COOLDOWN_MS = 8_000L;
    public static final int MAX_SCANS_PER_HOUR = 12;
    public static final int MAX_SCANS_PER_DAY = 30;
    private static final long ONE_HOUR_MS = 60L * 60L * 1000L;
    private static final long ONE_DAY_MS = 24L * ONE_HOUR_MS;
    private static final String PREFS_NAME = "nextbell_ai_usage_v1";
    private static final String KEY_SCAN_TIMESTAMPS = "scan_timestamps_ms";
    private static final String KEY_LAST_SCAN_MS = "last_scan_ms";

    public interface Storage {
        String getString(String key, String def);
        void putString(String key, String value);
        long getLong(String key, long def);
        void putLong(String key, long value);
    }

    public interface Clock {
        long nowMs();
    }

    public static final class Decision {
        public final boolean allowed;
        public final long retryAfterSeconds;
        public final String userMessage;

        private Decision(boolean allowed, long retryAfterSeconds, String userMessage) {
            this.allowed = allowed;
            this.retryAfterSeconds = retryAfterSeconds;
            this.userMessage = userMessage;
        }

        public static Decision allow() {
            return new Decision(true, 0L, "");
        }

        public static Decision deny(long retryAfterSeconds, String userMessage) {
            return new Decision(false, Math.max(1L, retryAfterSeconds), userMessage);
        }
    }

    private static final class SharedPrefsStorage implements Storage {
        private final SharedPreferences prefs;

        SharedPrefsStorage(Context context) {
            this.prefs = context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        }

        @Override public String getString(String key, String def) {
            return prefs.getString(key, def);
        }

        @Override public void putString(String key, String value) {
            prefs.edit().putString(key, value).apply();
        }

        @Override public long getLong(String key, long def) {
            return prefs.getLong(key, def);
        }

        @Override public void putLong(String key, long value) {
            prefs.edit().putLong(key, value).apply();
        }
    }

    private static volatile AiUsageLimiter sharedInstance;

    public static AiUsageLimiter shared(Context context) {
        if (sharedInstance == null) {
            synchronized (AiUsageLimiter.class) {
                if (sharedInstance == null) {
                    sharedInstance = new AiUsageLimiter(
                            new SharedPrefsStorage(context), System::currentTimeMillis);
                }
            }
        }
        return sharedInstance;
    }

    private final Storage storage;
    private final Clock clock;
    private final AtomicBoolean scanInFlight = new AtomicBoolean(false);

    public AiUsageLimiter(Storage storage, Clock clock) {
        this.storage = storage;
        this.clock = clock;
    }

    /** Checks whether a new timetable scan can start and acquires the in-flight lock if allowed. */
    public synchronized Decision tryBeginScan() {
        if (scanInFlight.get()) {
            return Decision.deny(5L, "A timetable scan is already in progress. Please wait for it to finish.");
        }

        long now = clock.nowMs();
        long lastScan = storage.getLong(KEY_LAST_SCAN_MS, 0L);
        if (lastScan > 0L && now >= lastScan && (now - lastScan) < MIN_SCAN_COOLDOWN_MS) {
            long waitSec = Math.max(1L, (MIN_SCAN_COOLDOWN_MS - (now - lastScan) + 999L) / 1000L);
            return Decision.deny(waitSec,
                    "Please wait " + waitSec + "s before starting another AI timetable scan.");
        }

        List<Long> recent = pruneOldTimestamps(loadTimestamps(), now);
        int lastHour = 0;
        for (long ts : recent) {
            if ((now - ts) < ONE_HOUR_MS) lastHour++;
        }
        if (lastHour >= MAX_SCANS_PER_HOUR) {
            return Decision.deny(60L,
                    "Hourly AI timetable scan limit reached (" + MAX_SCANS_PER_HOUR
                            + "/hour). Try again later or import a CSV/TXT schedule.");
        }
        if (recent.size() >= MAX_SCANS_PER_DAY) {
            return Decision.deny(3600L,
                    "Daily AI timetable scan limit reached (" + MAX_SCANS_PER_DAY
                            + "/day). Try again tomorrow or import a CSV/TXT schedule.");
        }

        scanInFlight.set(true);
        return Decision.allow();
    }

    /** Records an actual outbound AI scan dispatch against the rolling usage window. */
    public synchronized void recordScanDispatched() {
        long now = clock.nowMs();
        List<Long> updated = pruneOldTimestamps(loadTimestamps(), now);
        updated.add(now);
        saveTimestamps(updated);
        storage.putLong(KEY_LAST_SCAN_MS, now);
    }

    /** Releases the in-flight lock after completion or pre-dispatch validation failure. */
    public void finishScan() {
        scanInFlight.set(false);
    }

    private List<Long> loadTimestamps() {
        String raw = storage.getString(KEY_SCAN_TIMESTAMPS, "");
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        List<Long> out = new ArrayList<>();
        for (String part : raw.split(",")) {
            try {
                long v = Long.parseLong(part.trim());
                if (v > 0L) out.add(v);
            } catch (NumberFormatException ignored) {}
        }
        return out;
    }

    private List<Long> pruneOldTimestamps(List<Long> timestamps, long now) {
        List<Long> kept = new ArrayList<>();
        for (long ts : timestamps) {
            if (ts <= now && (now - ts) < ONE_DAY_MS) {
                kept.add(ts);
            }
        }
        Collections.sort(kept);
        return kept;
    }

    private void saveTimestamps(List<Long> timestamps) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < timestamps.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(timestamps.get(i));
        }
        storage.putString(KEY_SCAN_TIMESTAMPS, sb.toString());
    }
}
