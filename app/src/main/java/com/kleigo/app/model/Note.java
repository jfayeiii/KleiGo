package com.kleigo.app.model;

/**
 * Represents a note or diary entry. Use {@link #TYPE_NOTE} for quick notes
 * and {@link #TYPE_DIARY} for diary entries. Both can optionally be locked
 * with a password.
 */
public class Note {

    public static final int TYPE_NOTE  = 0;
    public static final int TYPE_DIARY = 1;

    public long   id;
    public long   userId;
    public int    type;          // TYPE_NOTE or TYPE_DIARY
    public String title;
    public String content;
    public boolean isLocked;
    public String passwordHash;  // null if not locked
    public long   createdAt;
    public long   updatedAt;

    public Note() {}

    public Note(long userId, int type, String title, String content) {
        this.userId  = userId;
        this.type    = type;
        this.title   = title;
        this.content = content;
    }

    /** Backward-compatible 3-arg constructor — defaults to TYPE_NOTE. */
    public Note(long userId, String title, String content) {
        this(userId, TYPE_NOTE, title, content);
    }
}
