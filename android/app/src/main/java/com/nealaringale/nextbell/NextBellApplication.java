package com.nealaringale.nextbell;

import android.app.Application;

import com.google.firebase.FirebaseApp;

/**
 * Application bootstrap.
 *
 * Firebase is optional at build time so the local-first app remains buildable
 * without a private google-services.json. When configured, App Check is installed
 * before an activity can send a Firebase AI Logic request.
 */
public final class NextBellApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();

        FirebaseApp firebaseApp = FirebaseApp.initializeApp(this);
        if (firebaseApp != null) {
            AppCheckSetup.install(this);
        }
    }
}
