package com.nealaringale.nextbell;

import android.app.Application;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/** App bootstrap: initialise Firebase App Check before any Firebase feature is used. */
public final class NextBellApplication extends Application {
    private static volatile NextBellApplication instance;

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        try {
            FirebaseApp app = FirebaseApp.initializeApp(this);
            if (app != null) {
                FirebaseAppCheck appCheck = FirebaseAppCheck.getInstance(app);
                if (BuildConfig.DEBUG) {
                    appCheck.installAppCheckProviderFactory(
                            DebugAppCheckProviderFactory.getInstance());
                } else {
                    appCheck.installAppCheckProviderFactory(
                            PlayIntegrityAppCheckProviderFactory.getInstance());
                }
            }
        } catch (Exception ignored) {
            // Firebase remains optional for offline/manual timetable use.
        }
    }

    public static NextBellApplication getInstance() {
        return instance;
    }
}
