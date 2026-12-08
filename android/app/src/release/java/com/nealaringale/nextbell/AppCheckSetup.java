package com.nealaringale.nextbell;

import android.content.Context;

import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/** Release builds use Play Integrity; never ship a debug App Check token. */
final class AppCheckSetup {
    private AppCheckSetup() {}

    static void install(Context context) {
        FirebaseAppCheck.getInstance()
                .installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance());
    }
}
