package com.shadowmode.app;

import android.app.Application;
import android.util.Log;

import com.google.firebase.FirebaseApp;

/**
 * Application class — initialises Firebase once on process start.
 */
public class ShadowModeApp extends Application {

    private static final String TAG = "ShadowModeApp";

    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseApp.initializeApp(this);
        Log.d(TAG, "Firebase initialised");
    }
}
