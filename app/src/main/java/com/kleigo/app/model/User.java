package com.kleigo.app.model;

/**
 * Represents a registered local user (stored offline in SQLite).
 */
public class User {
    public long id;
    public String username;
    public String passwordHash;

    public User() {}

    public User(String username, String passwordHash) {
        this.username = username;
        this.passwordHash = passwordHash;
    }
}
