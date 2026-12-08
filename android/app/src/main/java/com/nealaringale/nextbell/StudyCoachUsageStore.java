package com.nealaringale.nextbell;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.time.ZoneId;

/** Local daily request guard for the optional cloud Study Coach. */
public final class StudyCoachUsageStore {
    private static final String PREFS = "nextbell_study_coach";
    private static final String KEY_DATE = "request_date";
    private static final String KEY_COUNT = "request_count";
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private StudyCoachUsageStore() {}

    public static synchronized boolean tryConsume(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String today = LocalDate.now(INDIA).toString();
        String storedDate = prefs.getString(KEY_DATE, "");
        int current = today.equals(storedDate) ? prefs.getInt(KEY_COUNT, 0) : 0;
        if (current >= StudyCoachInputPolicy.MAX_REQUESTS_PER_DAY) {
            return false;
        }

        prefs.edit()
                .putString(KEY_DATE, today)
                .putInt(KEY_COUNT, current + 1)
                .apply();
        return true;
    }

    public static int remaining(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String today = LocalDate.now(INDIA).toString();
        int used = today.equals(prefs.getString(KEY_DATE, ""))
                ? prefs.getInt(KEY_COUNT, 0) : 0;
        return Math.max(0, StudyCoachInputPolicy.MAX_REQUESTS_PER_DAY - used);
    }
}
