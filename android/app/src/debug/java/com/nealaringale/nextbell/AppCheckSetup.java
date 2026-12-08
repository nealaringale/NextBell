package com.nealaringale.nextbell;

import android.content.Context;

import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

/** Debug builds use a locally registered App Check debug token. */
final class AppCheckSetup {
    private AppCheckSetup() {}

    static void install(Context context) {
        FirebaseAppCheck.getInstance()
                .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance());
    }
}
