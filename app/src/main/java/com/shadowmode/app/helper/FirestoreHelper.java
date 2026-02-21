package com.shadowmode.app.helper;

import android.util.Log;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;
import com.shadowmode.app.model.Post;
import com.shadowmode.app.model.User;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.annotation.Nullable;

/**
 * Centralised Firestore data-access helper for ShadowMode.
 *
 * Responsibilities:
 *  - Create / fetch user documents
 *  - Create posts
 *  - Real-time feed listener (filtered by city, expiry, visibility)
 *  - Report system with automatic hiding at threshold
 */
public class FirestoreHelper {

    private static final String TAG = "FirestoreHelper";

    // ── Collection names ───────────────────────────────────────────────────
    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_POSTS = "posts";

    // ── Field names ────────────────────────────────────────────────────────
    private static final String FIELD_UID           = "uid";
    private static final String FIELD_USERNAME      = "username";
    private static final String FIELD_PRIMARY_CITY  = "primaryCity";
    private static final String FIELD_CREATED_AT    = "createdAt";
    private static final String FIELD_POST_COUNT    = "postCount";
    private static final String FIELD_REPORT_COUNT  = "reportCount";

    private static final String FIELD_TEXT          = "text";
    private static final String FIELD_CITY          = "city";
    private static final String FIELD_EXPIRES_AT    = "expiresAt";
    private static final String FIELD_IS_HIDDEN     = "isHidden";
    private static final String FIELD_REACTION_COUNT= "reactionCount";
    private static final String FIELD_USER_ID       = "userId";

    // Auto-hide threshold
    private static final int REPORT_HIDE_THRESHOLD = 5;

    // 24-hour TTL in milliseconds
    private static final long TTL_MILLIS = 24L * 60 * 60 * 1000;

    private final FirebaseFirestore db;

    // Singleton instance
    private static volatile FirestoreHelper instance;

    private FirestoreHelper() {
        db = FirebaseFirestore.getInstance();
    }

    public static FirestoreHelper getInstance() {
        if (instance == null) {
            synchronized (FirestoreHelper.class) {
                if (instance == null) {
                    instance = new FirestoreHelper();
                }
            }
        }
        return instance;
    }

    // ── Callback interfaces ────────────────────────────────────────────────

    public interface UserCallback {
        void onSuccess(User user);
        void onFailure(Exception e);
    }

    public interface PostCallback {
        void onSuccess(String postId);
        void onFailure(Exception e);
    }

    public interface FeedCallback {
        void onUpdate(List<Post> posts);
        void onError(Exception e);
    }

    public interface ActionCallback {
        void onSuccess();
        void onFailure(Exception e);
    }

    // ── User Operations ────────────────────────────────────────────────────

    /**
     * Creates user document if absent, then fetches it.
     * Uses merge so existing data is never overwritten.
     */
    public void getOrCreateUser(@NonNull String uid, @NonNull String defaultCity,
                                @NonNull UserCallback callback) {
        DocumentReference userRef = db.collection(COLLECTION_USERS).document(uid);

        userRef.get().addOnSuccessListener(snapshot -> {
            if (snapshot.exists()) {
                User user = snapshot.toObject(User.class);
                callback.onSuccess(user);
            } else {
                // First-time user: create document
                String username = generateUsername();
                Map<String, Object> data = new HashMap<>();
                data.put(FIELD_UID,          uid);
                data.put(FIELD_USERNAME,     username);
                data.put(FIELD_PRIMARY_CITY, defaultCity);
                data.put(FIELD_CREATED_AT,   Timestamp.now());
                data.put(FIELD_POST_COUNT,   0);
                data.put(FIELD_REPORT_COUNT, 0);

                userRef.set(data, SetOptions.merge())
                        .addOnSuccessListener(unused -> {
                            User newUser = new User(uid, username, defaultCity, Timestamp.now());
                            callback.onSuccess(newUser);
                        })
                        .addOnFailureListener(callback::onFailure);
            }
        }).addOnFailureListener(callback::onFailure);
    }

    /**
     * Generates a random username like shadow_A3F9.
     */
    private String generateUsername() {
        String chars  = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        Random random = new Random();
        StringBuilder sb = new StringBuilder("shadow_");
        for (int i = 0; i < 4; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    // ── Post Operations ────────────────────────────────────────────────────

    /**
     * Creates a new post document in Firestore.
     * Automatically sets expiresAt = createdAt + 24 hours.
     * Also increments the user's postCount.
     */
    public void createPost(@NonNull String text,
                           @NonNull String city,
                           @NonNull String userId,
                           @NonNull PostCallback callback) {
        Timestamp now       = Timestamp.now();
        Timestamp expiresAt = new Timestamp(new Date(now.toDate().getTime() + TTL_MILLIS));

        Map<String, Object> postData = new HashMap<>();
        postData.put(FIELD_TEXT,           text);
        postData.put(FIELD_CITY,           city);
        postData.put(FIELD_USER_ID,        userId);
        postData.put(FIELD_CREATED_AT,     now);
        postData.put(FIELD_EXPIRES_AT,     expiresAt);
        postData.put(FIELD_IS_HIDDEN,      false);
        postData.put(FIELD_REACTION_COUNT, 0);
        postData.put(FIELD_REPORT_COUNT,   0);

        db.collection(COLLECTION_POSTS)
                .add(postData)
                .addOnSuccessListener(ref -> {
                    // Increment postCount on user document
                    db.collection(COLLECTION_USERS).document(userId)
                            .update(FIELD_POST_COUNT, FieldValue.increment(1));
                    callback.onSuccess(ref.getId());
                })
                .addOnFailureListener(callback::onFailure);
    }

    // ── Feed Listener ──────────────────────────────────────────────────────

    /**
     * Attaches a real-time snapshot listener for the given city feed.
     * Returns a {@link ListenerRegistration} which the caller must remove when done.
     */
    public ListenerRegistration listenToFeed(@NonNull String city,
                                             @NonNull FeedCallback callback) {
        Timestamp now = Timestamp.now();

        return db.collection(COLLECTION_POSTS)
                .whereEqualTo(FIELD_CITY,      city)
                .whereEqualTo(FIELD_IS_HIDDEN, false)
                .whereGreaterThan(FIELD_EXPIRES_AT, now)
                .orderBy(FIELD_EXPIRES_AT, Query.Direction.DESCENDING)
                .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Feed listener error", error);
                        callback.onError(error);
                        return;
                    }
                    if (snapshots != null) {
                        List<Post> posts = snapshots.toObjects(Post.class);
                        // Attach document IDs manually (toObjects does it via @DocumentId)
                        callback.onUpdate(posts);
                    }
                });
    }

    // ── Report System ──────────────────────────────────────────────────────

    /**
     * Increments reportCount on the given post.
     * If reportCount reaches REPORT_HIDE_THRESHOLD, sets isHidden = true atomically.
     */
    public void reportPost(@NonNull String postId, @NonNull ActionCallback callback) {
        DocumentReference postRef = db.collection(COLLECTION_POSTS).document(postId);

        db.runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(postRef);
            long currentReports = 0;
            if (snapshot.contains(FIELD_REPORT_COUNT)) {
                Long val = snapshot.getLong(FIELD_REPORT_COUNT);
                if (val != null) currentReports = val;
            }
            long newReports = currentReports + 1;

            Map<String, Object> updates = new HashMap<>();
            updates.put(FIELD_REPORT_COUNT, newReports);
            if (newReports >= REPORT_HIDE_THRESHOLD) {
                updates.put(FIELD_IS_HIDDEN, true);
            }
            transaction.update(postRef, updates);
            return null;
        }).addOnSuccessListener(unused -> callback.onSuccess())
          .addOnFailureListener(callback::onFailure);
    }
}
