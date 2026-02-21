package com.shadowmode.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.shadowmode.app.R;
import com.shadowmode.app.helper.FirestoreHelper;

/**
 * SplashActivity — entry point.
 *
 * Responsibilities:
 *  1. Sign in anonymously (or reuse existing anonymous session)
 *  2. Ensure user document exists in Firestore
 *  3. Navigate to MainActivity
 */
public class SplashActivity extends AppCompatActivity {

    private static final String TAG          = "SplashActivity";
    private static final String DEFAULT_CITY = "Mumbai";

    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        auth = FirebaseAuth.getInstance();
        signInAnonymously();
    }

    // ── Anonymous Auth ─────────────────────────────────────────────────────

    private void signInAnonymously() {
        FirebaseUser currentUser = auth.getCurrentUser();

        if (currentUser != null) {
            // Already signed in — skip sign-in, go straight to user setup
            Log.d(TAG, "Reusing existing anonymous session: " + currentUser.getUid());
            ensureUserDocument(currentUser.getUid());
        } else {
            auth.signInAnonymously()
                    .addOnSuccessListener(result -> {
                        FirebaseUser user = result.getUser();
                        if (user != null) {
                            Log.d(TAG, "Anonymous sign-in success: " + user.getUid());
                            ensureUserDocument(user.getUid());
                        } else {
                            handleAuthError(new IllegalStateException("Firebase user is null after sign-in"));
                        }
                    })
                    .addOnFailureListener(this::handleAuthError);
        }
    }

    // ── User Document Setup ────────────────────────────────────────────────

    private void ensureUserDocument(String uid) {
        FirestoreHelper.getInstance().getOrCreateUser(uid, DEFAULT_CITY, new FirestoreHelper.UserCallback() {
            @Override
            public void onSuccess(com.shadowmode.app.model.User user) {
                Log.d(TAG, "User ready: " + user.getUsername());
                navigateToMain(uid, user.getPrimaryCity());
            }

            @Override
            public void onFailure(Exception e) {
                Log.e(TAG, "Failed to set up user document", e);
                // Proceed anyway — user doc might succeed on retry
                navigateToMain(uid, DEFAULT_CITY);
            }
        });
    }

    // ── Navigation ─────────────────────────────────────────────────────────

    private void navigateToMain(String uid, String city) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_UID,  uid);
        intent.putExtra(MainActivity.EXTRA_CITY, city);
        startActivity(intent);
        finish();
    }

    // ── Error Handling ─────────────────────────────────────────────────────

    private void handleAuthError(Exception e) {
        Log.e(TAG, "Anonymous sign-in failed", e);
        Toast.makeText(this, getString(R.string.error_auth_failed), Toast.LENGTH_LONG).show();
        // Brief delay before retrying
        new android.os.Handler(getMainLooper()).postDelayed(this::signInAnonymously, 3000);
    }
}
