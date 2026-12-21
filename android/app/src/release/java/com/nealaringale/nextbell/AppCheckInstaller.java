package com.nealaringale.nextbell;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/** Production App Check provider installer using Google Play Integrity. */
final class AppCheckInstaller {
    private AppCheckInstaller() {}

    static void install(FirebaseApp app) {
        FirebaseAppCheck.getInstance(app)
                .installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance());
    }
}
