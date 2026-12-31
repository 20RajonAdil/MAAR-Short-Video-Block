package com.maar.blocker;

/** All of these, in order, are needed to unlock. Only SHA-256 hashes are stored, never the passwords. */
final class Passwords {
    static final String[] ALL = {
        "d13865f97755f6d115ce1e8d93beeb5984eea3544a88b34e71ac46918fead387",
        "482745c503e191c77651c950fd316867b1f9ec794122c323a2895a3378f407bb",
        "25bfd2683611ac1ec7ec1711b74bcde797481b88558b0fa4ae94f53f5fa84570" };
    static final String EMAIL = "www.20rajan@gmail.com";

    static boolean matches(int i, String typed) {
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(typed.getBytes("UTF-8"));
            return String.format("%064x", new java.math.BigInteger(1, d)).equals(ALL[i]);
        } catch (Exception e) {
            return false;
        }
    }
}
