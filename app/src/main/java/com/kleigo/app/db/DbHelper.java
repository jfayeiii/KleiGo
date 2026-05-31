package com.kleigo.app.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.kleigo.app.model.Note;
import com.kleigo.app.model.Task;
import com.kleigo.app.model.User;

import java.util.ArrayList;
import java.util.List;

/**
 * Single SQLite helper that owns the whole offline data layer:
 * users, notes, diary entries, and tasks/events.
 *
 * DB_VERSION history:
 *   1 -> original schema
 *   2 -> added "type" column to notes (0 = note, 1 = diary)
 */
public class DbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME    = "kleigo.db";
    private static final int    DB_VERSION = 2;

    // ----- users -----
    public static final String T_USER = "users";
    public static final String U_ID   = "id";
    public static final String U_NAME = "username";
    public static final String U_PASS = "password_hash";

    // ----- notes -----
    public static final String T_NOTE    = "notes";
    public static final String N_ID      = "id";
    public static final String N_USER    = "user_id";
    public static final String N_TYPE    = "type";          // 0 = note, 1 = diary
    public static final String N_TITLE   = "title";
    public static final String N_CONTENT = "content";
    public static final String N_LOCKED  = "is_locked";
    public static final String N_PASS    = "password_hash";
    public static final String N_CREATED = "created_at";
    public static final String N_UPDATED = "updated_at";

    // ----- tasks -----
    public static final String T_TASK     = "tasks";
    public static final String K_ID       = "id";
    public static final String K_USER     = "user_id";
    public static final String K_TITLE    = "title";
    public static final String K_DETAILS  = "details";
    public static final String K_DONE     = "is_done";
    public static final String K_DUE      = "due_at";
    public static final String K_REMINDER = "has_reminder";
    public static final String K_CREATED  = "created_at";

    private static DbHelper instance;

    public static synchronized DbHelper get(Context ctx) {
        if (instance == null) {
            instance = new DbHelper(ctx.getApplicationContext());
        }
        return instance;
    }

    private DbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_USER + " (" +
                U_ID   + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                U_NAME + " TEXT UNIQUE NOT NULL, " +
                U_PASS + " TEXT NOT NULL)");

        db.execSQL("CREATE TABLE " + T_NOTE + " (" +
                N_ID      + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                N_USER    + " INTEGER NOT NULL, " +
                N_TYPE    + " INTEGER DEFAULT 0, " +
                N_TITLE   + " TEXT, " +
                N_CONTENT + " TEXT, " +
                N_LOCKED  + " INTEGER DEFAULT 0, " +
                N_PASS    + " TEXT, " +
                N_CREATED + " INTEGER, " +
                N_UPDATED + " INTEGER)");

        db.execSQL("CREATE TABLE " + T_TASK + " (" +
                K_ID       + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                K_USER     + " INTEGER NOT NULL, " +
                K_TITLE    + " TEXT, " +
                K_DETAILS  + " TEXT, " +
                K_DONE     + " INTEGER DEFAULT 0, " +
                K_DUE      + " INTEGER DEFAULT 0, " +
                K_REMINDER + " INTEGER DEFAULT 0, " +
                K_CREATED  + " INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // Safe additive migration -- existing rows default to TYPE_NOTE (0).
            db.execSQL("ALTER TABLE " + T_NOTE + " ADD COLUMN " + N_TYPE + " INTEGER DEFAULT 0");
        }
    }

    // =========================================================
    //  USERS
    // =========================================================

    /** @return new user id, or -1 if the username already exists. */
    public long createUser(String username, String passwordHash) {
        if (findUser(username) != null) return -1;
        ContentValues cv = new ContentValues();
        cv.put(U_NAME, username);
        cv.put(U_PASS, passwordHash);
        return getWritableDatabase().insert(T_USER, null, cv);
    }

    public User findUser(String username) {
        Cursor c = getReadableDatabase().query(T_USER, null,
                U_NAME + "=?", new String[]{username}, null, null, null);
        User u = null;
        if (c.moveToFirst()) {
            u = new User();
            u.id           = c.getLong(c.getColumnIndexOrThrow(U_ID));
            u.username     = c.getString(c.getColumnIndexOrThrow(U_NAME));
            u.passwordHash = c.getString(c.getColumnIndexOrThrow(U_PASS));
        }
        c.close();
        return u;
    }

    // =========================================================
    //  NOTES / DIARY
    // =========================================================

    public long insertNote(Note n) {
        long now = System.currentTimeMillis();
        ContentValues cv = new ContentValues();
        cv.put(N_USER,    n.userId);
        cv.put(N_TYPE,    n.type);
        cv.put(N_TITLE,   n.title);
        cv.put(N_CONTENT, n.content);
        cv.put(N_LOCKED,  n.isLocked ? 1 : 0);
        cv.put(N_PASS,    n.passwordHash);
        cv.put(N_CREATED, now);
        cv.put(N_UPDATED, now);
        return getWritableDatabase().insert(T_NOTE, null, cv);
    }

    public void updateNote(Note n) {
        ContentValues cv = new ContentValues();
        cv.put(N_TYPE,    n.type);
        cv.put(N_TITLE,   n.title);
        cv.put(N_CONTENT, n.content);
        cv.put(N_LOCKED,  n.isLocked ? 1 : 0);
        cv.put(N_PASS,    n.passwordHash);
        cv.put(N_UPDATED, System.currentTimeMillis());
        getWritableDatabase().update(T_NOTE, cv, N_ID + "=?",
                new String[]{String.valueOf(n.id)});
    }

    public void deleteNote(long id) {
        getWritableDatabase().delete(T_NOTE, N_ID + "=?",
                new String[]{String.valueOf(id)});
    }

    /** All notes of a given type for a user, newest first. */
    public List<Note> getNotes(long userId, int type) {
        List<Note> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query(T_NOTE, null,
                N_USER + "=? AND " + N_TYPE + "=?",
                new String[]{String.valueOf(userId), String.valueOf(type)},
                null, null, N_UPDATED + " DESC");
        while (c.moveToNext()) list.add(readNote(c));
        c.close();
        return list;
    }

    /** All notes (any type) for a user -- legacy. */
    public List<Note> getNotes(long userId) {
        List<Note> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query(T_NOTE, null,
                N_USER + "=?", new String[]{String.valueOf(userId)},
                null, null, N_UPDATED + " DESC");
        while (c.moveToNext()) list.add(readNote(c));
        c.close();
        return list;
    }

    public int countNotes(long userId, int type) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM " + T_NOTE +
                " WHERE " + N_USER + "=? AND " + N_TYPE + "=?",
                new String[]{String.valueOf(userId), String.valueOf(type)});
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        return count;
    }

    public int countTasks(long userId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM " + T_TASK + " WHERE " + K_USER + "=?",
                new String[]{String.valueOf(userId)});
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        return count;
    }

    public int countTasksDone(long userId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM " + T_TASK +
                " WHERE " + K_USER + "=? AND " + K_DONE + "=1",
                new String[]{String.valueOf(userId)});
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        return count;
    }

    public Note getNote(long id) {
        Cursor c = getReadableDatabase().query(T_NOTE, null,
                N_ID + "=?", new String[]{String.valueOf(id)}, null, null, null);
        Note n = null;
        if (c.moveToFirst()) n = readNote(c);
        c.close();
        return n;
    }

    private Note readNote(Cursor c) {
        Note n = new Note();
        n.id           = c.getLong(c.getColumnIndexOrThrow(N_ID));
        n.userId       = c.getLong(c.getColumnIndexOrThrow(N_USER));
        n.type         = c.getInt(c.getColumnIndexOrThrow(N_TYPE));
        n.title        = c.getString(c.getColumnIndexOrThrow(N_TITLE));
        n.content      = c.getString(c.getColumnIndexOrThrow(N_CONTENT));
        n.isLocked     = c.getInt(c.getColumnIndexOrThrow(N_LOCKED)) == 1;
        n.passwordHash = c.getString(c.getColumnIndexOrThrow(N_PASS));
        n.createdAt    = c.getLong(c.getColumnIndexOrThrow(N_CREATED));
        n.updatedAt    = c.getLong(c.getColumnIndexOrThrow(N_UPDATED));
        return n;
    }

    // =========================================================
    //  TASKS / EVENTS
    // =========================================================

    public long insertTask(Task t) {
        ContentValues cv = new ContentValues();
        cv.put(K_USER,     t.userId);
        cv.put(K_TITLE,    t.title);
        cv.put(K_DETAILS,  t.details);
        cv.put(K_DONE,     t.isDone ? 1 : 0);
        cv.put(K_DUE,      t.dueAt);
        cv.put(K_REMINDER, t.hasReminder ? 1 : 0);
        cv.put(K_CREATED,  System.currentTimeMillis());
        return getWritableDatabase().insert(T_TASK, null, cv);
    }

    public void updateTask(Task t) {
        ContentValues cv = new ContentValues();
        cv.put(K_TITLE,    t.title);
        cv.put(K_DETAILS,  t.details);
        cv.put(K_DONE,     t.isDone ? 1 : 0);
        cv.put(K_DUE,      t.dueAt);
        cv.put(K_REMINDER, t.hasReminder ? 1 : 0);
        getWritableDatabase().update(T_TASK, cv, K_ID + "=?",
                new String[]{String.valueOf(t.id)});
    }

    public void setTaskDone(long id, boolean done) {
        ContentValues cv = new ContentValues();
        cv.put(K_DONE, done ? 1 : 0);
        getWritableDatabase().update(T_TASK, cv, K_ID + "=?",
                new String[]{String.valueOf(id)});
    }

    public void deleteTask(long id) {
        getWritableDatabase().delete(T_TASK, K_ID + "=?",
                new String[]{String.valueOf(id)});
    }

    public List<Task> getTasks(long userId) {
        List<Task> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query(T_TASK, null,
                K_USER + "=?", new String[]{String.valueOf(userId)},
                null, null,
                K_DONE + " ASC, " +
                "CASE WHEN " + K_DUE + "=0 THEN 1 ELSE 0 END ASC, " + K_DUE + " ASC");
        while (c.moveToNext()) list.add(readTask(c));
        c.close();
        return list;
    }

    public List<Task> getTasksForDay(long userId, long dayStart, long dayEnd) {
        List<Task> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query(T_TASK, null,
                K_USER + "=? AND " + K_DUE + ">=? AND " + K_DUE + "<=? AND " + K_DUE + ">0",
                new String[]{String.valueOf(userId), String.valueOf(dayStart), String.valueOf(dayEnd)},
                null, null, K_DUE + " ASC");
        while (c.moveToNext()) list.add(readTask(c));
        c.close();
        return list;
    }

    public Task getTask(long id) {
        Cursor c = getReadableDatabase().query(T_TASK, null,
                K_ID + "=?", new String[]{String.valueOf(id)}, null, null, null);
        Task t = null;
        if (c.moveToFirst()) t = readTask(c);
        c.close();
        return t;
    }

    public List<Task> getPendingReminders() {
        List<Task> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query(T_TASK, null,
                K_REMINDER + "=1 AND " + K_DONE + "=0 AND " + K_DUE + ">?",
                new String[]{String.valueOf(System.currentTimeMillis())},
                null, null, null);
        while (c.moveToNext()) list.add(readTask(c));
        c.close();
        return list;
    }

    private Task readTask(Cursor c) {
        Task t = new Task();
        t.id          = c.getLong(c.getColumnIndexOrThrow(K_ID));
        t.userId      = c.getLong(c.getColumnIndexOrThrow(K_USER));
        t.title       = c.getString(c.getColumnIndexOrThrow(K_TITLE));
        t.details     = c.getString(c.getColumnIndexOrThrow(K_DETAILS));
        t.isDone      = c.getInt(c.getColumnIndexOrThrow(K_DONE)) == 1;
        t.dueAt       = c.getLong(c.getColumnIndexOrThrow(K_DUE));
        t.hasReminder = c.getInt(c.getColumnIndexOrThrow(K_REMINDER)) == 1;
        t.createdAt   = c.getLong(c.getColumnIndexOrThrow(K_CREATED));
        return t;
    }
}
