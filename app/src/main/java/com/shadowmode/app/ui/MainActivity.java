package com.shadowmode.app.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.firebase.firestore.ListenerRegistration;
import com.shadowmode.app.R;
import com.shadowmode.app.adapter.PostAdapter;
import com.shadowmode.app.databinding.ActivityMainBinding;
import com.shadowmode.app.helper.FirestoreHelper;
import com.shadowmode.app.model.Post;

import java.util.List;

/**
 * MainActivity — the main feed screen.
 *
 * Shows:
 *  - App bar with city selector
 *  - Character-limited text input + send button
 *  - Live RecyclerView feed filtered by city / expiry
 */
public class MainActivity extends AppCompatActivity implements PostAdapter.OnReportClickListener {

    private static final String TAG = "MainActivity";

    // Intent extras
    public static final String EXTRA_UID  = "extra_uid";
    public static final String EXTRA_CITY = "extra_city";

    // Max allowed post length
    private static final int MAX_POST_LENGTH = 30;

    // ── State ──────────────────────────────────────────────────────────────
    private ActivityMainBinding binding;
    private PostAdapter          postAdapter;
    private FirestoreHelper      firestoreHelper;
    private ListenerRegistration feedListener;

    private String currentUid;
    private String currentCity;

    // ── Lifecycle ──────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Read extras from SplashActivity
        currentUid  = getIntent().getStringExtra(EXTRA_UID);
        currentCity = getIntent().getStringExtra(EXTRA_CITY);
        if (currentCity == null || currentCity.isEmpty()) {
            currentCity = getString(R.string.default_city);
        }

        firestoreHelper = FirestoreHelper.getInstance();

        setupCitySelector();
        setupInputArea();
        setupRecyclerView();
        attachFeedListener();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        detachFeedListener();
    }

    // ── City Selector ──────────────────────────────────────────────────────

    private void setupCitySelector() {
        String[] cities = getResources().getStringArray(R.array.cities);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                R.layout.item_city_dropdown,
                cities
        );
        binding.spinnerCity.setAdapter(adapter);
        binding.spinnerCity.setText(currentCity, false);

        binding.spinnerCity.setOnItemClickListener((parent, view, position, id) -> {
            String selected = (String) parent.getItemAtPosition(position);
            if (!selected.equals(currentCity)) {
                currentCity = selected;
                onCityChanged();
            }
        });
    }

    private void onCityChanged() {
        clearFeed();
        detachFeedListener();
        attachFeedListener();
    }

    // ── Input / Send ───────────────────────────────────────────────────────

    private void setupInputArea() {
        // Live character counter
        binding.etPostText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                int length   = s.length();
                int remaining = MAX_POST_LENGTH - length;
                binding.tvCharCount.setText(String.valueOf(remaining));
                binding.tvCharCount.setTextColor(
                        remaining < 5
                                ? getColor(R.color.color_error)
                                : getColor(R.color.color_text_secondary)
                );
                binding.btnSend.setEnabled(length > 0 && length <= MAX_POST_LENGTH);
            }
        });

        binding.btnSend.setEnabled(false);
        binding.btnSend.setOnClickListener(v -> submitPost());
    }

    private void submitPost() {
        String text = binding.etPostText.getText().toString().trim();

        if (text.isEmpty()) {
            showToast(getString(R.string.error_empty_post));
            return;
        }
        if (text.length() > MAX_POST_LENGTH) {
            showToast(getString(R.string.error_post_too_long));
            return;
        }

        setPostingState(true);

        firestoreHelper.createPost(text, currentCity, currentUid, new FirestoreHelper.PostCallback() {
            @Override
            public void onSuccess(String postId) {
                Log.d(TAG, "Post created: " + postId);
                runOnUiThread(() -> {
                    binding.etPostText.setText("");
                    setPostingState(false);
                });
            }

            @Override
            public void onFailure(Exception e) {
                Log.e(TAG, "Post creation failed", e);
                runOnUiThread(() -> {
                    showToast(getString(R.string.error_post_failed));
                    setPostingState(false);
                });
            }
        });
    }

    /** Disables/enables the input area while a post is being uploaded. */
    private void setPostingState(boolean isPosting) {
        binding.etPostText.setEnabled(!isPosting);
        binding.btnSend.setEnabled(!isPosting);
        binding.progressBar.setVisibility(isPosting ? View.VISIBLE : View.GONE);
    }

    // ── RecyclerView ───────────────────────────────────────────────────────

    private void setupRecyclerView() {
        postAdapter = new PostAdapter(this);
        binding.rvFeed.setLayoutManager(new LinearLayoutManager(this));
        binding.rvFeed.setAdapter(postAdapter);
        binding.rvFeed.setHasFixedSize(false);
    }

    // ── Feed Listener ──────────────────────────────────────────────────────

    private void attachFeedListener() {
        showLoadingState(true);

        feedListener = firestoreHelper.listenToFeed(currentCity, new FirestoreHelper.FeedCallback() {
            @Override
            public void onUpdate(List<Post> posts) {
                runOnUiThread(() -> {
                    showLoadingState(false);
                    updateEmptyState(posts.isEmpty());
                    postAdapter.submitList(posts);
                });
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Feed error", e);
                runOnUiThread(() -> {
                    showLoadingState(false);
                    showToast(getString(R.string.error_feed_failed));
                });
            }
        });
    }

    private void detachFeedListener() {
        if (feedListener != null) {
            feedListener.remove();
            feedListener = null;
        }
    }

    private void clearFeed() {
        postAdapter.submitList(new java.util.ArrayList<>());
    }

    // ── Report ─────────────────────────────────────────────────────────────

    @Override
    public void onReportClick(Post post, int position) {
        String docId = post.getDocumentId();
        if (docId == null || docId.isEmpty()) return;

        firestoreHelper.reportPost(docId, new FirestoreHelper.ActionCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> showToast(getString(R.string.report_success)));
            }

            @Override
            public void onFailure(Exception e) {
                Log.e(TAG, "Report failed", e);
                runOnUiThread(() -> showToast(getString(R.string.error_report_failed)));
            }
        });
    }

    // ── UI Helpers ─────────────────────────────────────────────────────────

    private void showLoadingState(boolean loading) {
        binding.feedProgressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.rvFeed.setVisibility(loading ? View.GONE : View.VISIBLE);
    }

    private void updateEmptyState(boolean isEmpty) {
        binding.tvEmptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
