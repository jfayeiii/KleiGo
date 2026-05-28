package com.kleigo.app.model;

/**
 * Represents a to-do task / scheduled event. Holds an optional due date+time
 * used for the calendar view and for reminder notifications.
 */
public class Task {
    public long id;
    public long userId;
    public String title;
    public String details;
    public boolean isDone;
    public long dueAt;        // epoch millis, 0 = no date
    public boolean hasReminder;
    public long createdAt;

    public Task() {}

    public Task(long userId, String title, String details) {
        this.userId = userId;
        this.title = title;
        this.details = details;
    }
}
