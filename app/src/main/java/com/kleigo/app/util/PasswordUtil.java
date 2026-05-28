package com.kleigo.app.util;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Simple SHA-256 hashing for offline password storage. Salt is the username so
 * identical passwords for different users produce different hashes.
 */
public final class PasswordUtil {

    private PasswordUtil() {}

    public static String hash(String salt, String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((salt + "::kleigo::" + raw).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException | java.io.UnsupportedEncodingException e) {
            // Fallback (should never happen on Android)
            return Integer.toHexString((salt + raw).hashCode());
        }
    }

    public static boolean matches(String salt, String raw, String hash) {
        if (hash == null) return false;
        return hash.equals(hash(salt, raw));
    }
}
