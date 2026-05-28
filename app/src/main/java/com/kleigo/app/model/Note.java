package com.kleigo.app.model;

/**
 * Represents a diary entry / note. Can optionally be locked with a password.
 */
public class Note {
    public long id;
    public long userId;
    public String title;
    public String content;
    public boolean isLocked;
    public String passwordHash; // null if not locked
    public long createdAt;
    public long updatedAt;

    public Note() {}

    public Note(long userId, String title, String content) {
        this.userId = userId;
        this.title = title;
        this.content = content;
    }
}
