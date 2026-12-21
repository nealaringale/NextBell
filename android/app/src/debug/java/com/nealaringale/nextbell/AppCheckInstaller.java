package com.nealaringale.nextbell;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

/** Debug-only App Check provider installer (never packaged into release builds). */
final class AppCheckInstaller {
    private AppCheckInstaller() {}

    static void install(FirebaseApp app) {
        FirebaseAppCheck.getInstance(app)
                .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance());
    }
}
