package com.shadowmode.app.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.PropertyName;

/**
 * Immutable model representing a ShadowMode post document in Firestore.
 * All fields map directly to Firestore field names.
 */
public class Post {

    @DocumentId
    private String documentId;

    private String text;
    private String city;
    private String userId;

    @PropertyName("createdAt")
    private Timestamp createdAt;

    @PropertyName("expiresAt")
    private Timestamp expiresAt;

    @PropertyName("isHidden")
    private boolean isHidden;

    @PropertyName("reactionCount")
    private int reactionCount;

    @PropertyName("reportCount")
    private int reportCount;

    // Required empty constructor for Firestore deserialization
    public Post() {}

    public Post(String text, String city, String userId,
                Timestamp createdAt, Timestamp expiresAt) {
        this.text         = text;
        this.city         = city;
        this.userId       = userId;
        this.createdAt    = createdAt;
        this.expiresAt    = expiresAt;
        this.isHidden     = false;
        this.reactionCount = 0;
        this.reportCount  = 0;
    }

    // ── Getters ──────────────────────────────────────────────────────────
    public String getDocumentId()  { return documentId; }
    public String getText()        { return text; }
    public String getCity()        { return city; }
    public String getUserId()      { return userId; }
    public Timestamp getCreatedAt(){ return createdAt; }
    public Timestamp getExpiresAt(){ return expiresAt; }
    public boolean isHidden()      { return isHidden; }
    public int getReactionCount()  { return reactionCount; }
    public int getReportCount()    { return reportCount; }

    // ── Setters ──────────────────────────────────────────────────────────
    public void setDocumentId(String documentId)   { this.documentId = documentId; }
    public void setText(String text)               { this.text = text; }
    public void setCity(String city)               { this.city = city; }
    public void setUserId(String userId)           { this.userId = userId; }
    public void setCreatedAt(Timestamp createdAt)  { this.createdAt = createdAt; }
    public void setExpiresAt(Timestamp expiresAt)  { this.expiresAt = expiresAt; }
    public void setHidden(boolean hidden)          { isHidden = hidden; }
    public void setReactionCount(int reactionCount){ this.reactionCount = reactionCount; }
    public void setReportCount(int reportCount)    { this.reportCount = reportCount; }
}
