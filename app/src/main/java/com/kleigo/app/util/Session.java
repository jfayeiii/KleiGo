package com.kleigo.app.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Tracks the currently logged-in user across activities using SharedPreferences.
 * This only stores the user id (a local row id), not any sensitive data.
 */
public final class Session {

    private static final String PREFS = "kleigo_session";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USERNAME = "username";

    private Session() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void login(Context ctx, long userId, String username) {
        prefs(ctx).edit()
                .putLong(KEY_USER_ID, userId)
                .putString(KEY_USERNAME, username)
                .apply();
    }

    public static void logout(Context ctx) {
        prefs(ctx).edit().clear().apply();
    }

    public static boolean isLoggedIn(Context ctx) {
        return prefs(ctx).getLong(KEY_USER_ID, -1) != -1;
    }

    public static long getUserId(Context ctx) {
        return prefs(ctx).getLong(KEY_USER_ID, -1);
    }

    public static String getUsername(Context ctx) {
        return prefs(ctx).getString(KEY_USERNAME, "");
    }
}
