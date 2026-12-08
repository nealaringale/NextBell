package com.nealaringale.nextbell;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

/** Debug-only App Check setup. Never ship a debug provider in release builds. */
public final class AppCheckSetup {
    private AppCheckSetup() {}

    public static void install(Context context) {
        if (FirebaseApp.getApps(context).isEmpty()) return;
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance());
    }
}
