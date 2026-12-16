package com.nealaringale.nextbell;

import android.app.Application;
import android.util.Log;
import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/** Initialises Firebase and App Check before Gemini scanning uses Firebase AI Logic. */
public final class NextBellApplication extends Application {
    private static final String TAG = "NextBellApp";
    private static volatile NextBellApplication instance;

    public static NextBellApplication getInstance() { return instance; }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        try {
            FirebaseApp app = FirebaseApp.initializeApp(this);
            if (app == null) {
                Log.w(TAG, "Firebase is not configured. Gemini scanning is unavailable.");
                return;
            }
            FirebaseAppCheck check = FirebaseAppCheck.getInstance(app);
            if (BuildConfig.DEBUG) {
                check.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance());
            } else {
                check.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance());
            }
        } catch (Exception error) {
            // Preserve offline functionality when Firebase has not been configured.
            Log.e(TAG, "Firebase/App Check initialisation failed.", error);
        }
    }
}
