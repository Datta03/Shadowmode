package com.shadowmode.app.adapter;

import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;
import com.shadowmode.app.R;
import com.shadowmode.app.model.Post;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * RecyclerView adapter for the ShadowMode post feed.
 *
 * Uses DiffUtil for efficient list updates to avoid full-list redraws.
 */
public class PostAdapter extends RecyclerView.Adapter<PostAdapter.PostViewHolder> {

    // ── Listener ───────────────────────────────────────────────────────────
    public interface OnReportClickListener {
        void onReportClick(Post post, int position);
    }

    // ── State ──────────────────────────────────────────────────────────────
    private List<Post> posts = new ArrayList<>();
    private final OnReportClickListener reportListener;

    public PostAdapter(@NonNull OnReportClickListener reportListener) {
        this.reportListener = reportListener;
    }

    // ── DiffUtil ───────────────────────────────────────────────────────────

    /**
     * Submits a new list and calculates the diff on the calling thread.
     * For very large lists consider moving DiffUtil to a background thread.
     */
    public void submitList(@NonNull List<Post> newPosts) {
        DiffUtil.DiffResult result = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return posts.size(); }
            @Override public int getNewListSize() { return newPosts.size(); }

            @Override
            public boolean areItemsTheSame(int oldPos, int newPos) {
                String oldId = posts.get(oldPos).getDocumentId();
                String newId = newPosts.get(newPos).getDocumentId();
                return oldId != null && oldId.equals(newId);
            }

            @Override
            public boolean areContentsTheSame(int oldPos, int newPos) {
                Post oldPost = posts.get(oldPos);
                Post newPost = newPosts.get(newPos);
                return oldPost.getReportCount() == newPost.getReportCount()
                        && oldPost.getReactionCount() == newPost.getReactionCount()
                        && oldPost.isHidden() == newPost.isHidden();
            }
        });

        posts = new ArrayList<>(newPosts);
        result.dispatchUpdatesTo(this);
    }

    // ── RecyclerView.Adapter overrides ─────────────────────────────────────

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_post, parent, false);
        return new PostViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder holder, int position) {
        holder.bind(posts.get(position));
    }

    @Override
    public int getItemCount() {
        return posts.size();
    }

    // ── ViewHolder ─────────────────────────────────────────────────────────

    class PostViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvPostText;
        private final TextView tvTimeLeft;
        private final TextView tvCity;
        private final ImageButton btnReport;

        PostViewHolder(@NonNull View itemView) {
            super(itemView);
            tvPostText = itemView.findViewById(R.id.tv_post_text);
            tvTimeLeft = itemView.findViewById(R.id.tv_time_left);
            tvCity     = itemView.findViewById(R.id.tv_city);
            btnReport  = itemView.findViewById(R.id.btn_report);
        }

        void bind(@NonNull Post post) {
            Context ctx = itemView.getContext();

            tvPostText.setText(post.getText());
            tvCity.setText(post.getCity());
            tvTimeLeft.setText(formatTimeLeft(post.getExpiresAt()));

            btnReport.setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_ID && reportListener != null) {
                    reportListener.onReportClick(post, pos);
                }
            });
        }

        /**
         * Returns a human-readable "Xh Ym left" or "Expired" string.
         */
        private String formatTimeLeft(Timestamp expiresAt) {
            if (expiresAt == null) return "";
            long millisLeft = expiresAt.toDate().getTime() - System.currentTimeMillis();
            if (millisLeft <= 0) return "Expiring…";

            long hours   = TimeUnit.MILLISECONDS.toHours(millisLeft);
            long minutes = TimeUnit.MILLISECONDS.toMinutes(millisLeft) % 60;

            if (hours > 0) {
                return hours + "h " + minutes + "m left";
            } else {
                return minutes + "m left";
            }
        }
    }
}
