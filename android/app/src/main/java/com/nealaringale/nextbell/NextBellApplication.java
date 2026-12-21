package com.nealaringale.nextbell;

import android.app.Application;
import android.content.Context;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

/** Initialises Firebase and App Check before Gemini scanning uses Firebase AI Logic. */
public final class NextBellApplication extends Application {
    private static final String TAG = "NextBellApp";
    private static volatile NextBellApplication instance;
    private static volatile boolean appCheckInstalled;

    public static NextBellApplication getInstance() { return instance; }

    public static boolean isAppCheckInstalled() { return appCheckInstalled; }

    /** Ensures Firebase and App Check are ready before any AI Logic call. */
    public static synchronized boolean ensureFirebaseAndAppCheck(Context context) {
        if (context == null) return false;
        Context appContext = context.getApplicationContext();
        FirebaseApp app = FirebaseApp.getApps(appContext).isEmpty()
                ? FirebaseApp.initializeApp(appContext)
                : FirebaseApp.getInstance();
        if (app == null || !hasValidOptions(app.getOptions())) {
            return false;
        }
        if (!appCheckInstalled) {
            AppCheckInstaller.install(app);
            appCheckInstalled = true;
        }
        return true;
    }

    public static boolean hasValidOptions(FirebaseOptions options) {
        if (options == null) return false;
        return !isBlank(options.getApiKey())
                && !isBlank(options.getApplicationId())
                && !isBlank(options.getProjectId());
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        try {
            if (!ensureFirebaseAndAppCheck(this)) {
                Log.w(TAG, "Firebase is not configured. Gemini scanning is unavailable.");
            }
        } catch (Exception error) {
            // Preserve offline functionality when Firebase has not been configured.
            Log.e(TAG, "Firebase/App Check initialisation failed.");
        }
    }
}
