package com.nealaringale.nextbell;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/** Production App Check uses Play Integrity, never the debug provider. */
public final class AppCheckSetup {
    private AppCheckSetup() {}

    public static void install(Context context) {
        if (FirebaseApp.getApps(context).isEmpty()) return;
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance());
    }
}
