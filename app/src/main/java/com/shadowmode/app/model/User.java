package com.shadowmode.app.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/**
 * Immutable model representing a ShadowMode user document in Firestore.
 */
public class User {

    @DocumentId
    private String uid;

    private String username;
    private String primaryCity;
    private Timestamp createdAt;
    private int postCount;
    private int reportCount;

    // Required empty constructor for Firestore deserialization
    public User() {}

    public User(String uid, String username, String primaryCity, Timestamp createdAt) {
        this.uid         = uid;
        this.username    = username;
        this.primaryCity = primaryCity;
        this.createdAt   = createdAt;
        this.postCount   = 0;
        this.reportCount = 0;
    }

    // ── Getters ──────────────────────────────────────────────────────────
    public String getUid()           { return uid; }
    public String getUsername()      { return username; }
    public String getPrimaryCity()   { return primaryCity; }
    public Timestamp getCreatedAt()  { return createdAt; }
    public int getPostCount()        { return postCount; }
    public int getReportCount()      { return reportCount; }

    // ── Setters ──────────────────────────────────────────────────────────
    public void setUid(String uid)                 { this.uid = uid; }
    public void setUsername(String username)       { this.username = username; }
    public void setPrimaryCity(String primaryCity) { this.primaryCity = primaryCity; }
    public void setCreatedAt(Timestamp createdAt)  { this.createdAt = createdAt; }
    public void setPostCount(int postCount)        { this.postCount = postCount; }
    public void setReportCount(int reportCount)    { this.reportCount = reportCount; }
}
