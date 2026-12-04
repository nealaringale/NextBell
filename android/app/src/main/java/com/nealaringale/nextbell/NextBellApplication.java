package com.nealaringale.nextbell;

import android.app.Application;

/** Application context for schedule consumers running outside an Activity. */
public final class NextBellApplication extends Application {
    private static volatile NextBellApplication instance;

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
    }

    public static NextBellApplication getInstance() {
        return instance;
    }
}
