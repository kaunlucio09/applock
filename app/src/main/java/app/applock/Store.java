package app.applock;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Guarda a senha (só o hash) e a lista de apps bloqueados. */
final class Store {
    private static final String K_HASH = "hash";
    private static final String K_SALT = "salt";
    private static final String K_LOCKED = "locked";

    private final SharedPreferences sp;

    Store(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("applock", Context.MODE_PRIVATE);
    }

    boolean hasPassword() {
        return sp.getString(K_HASH, null) != null;
    }

    void setPassword(String pw) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        sp.edit()
                .putString(K_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(K_HASH, Base64.encodeToString(hash(pw, salt), Base64.NO_WRAP))
                .apply();
    }

    boolean check(String pw) {
        String h = sp.getString(K_HASH, null);
        String s = sp.getString(K_SALT, null);
        if (h == null || s == null) return false;
        byte[] expected = Base64.decode(h, Base64.NO_WRAP);
        byte[] actual = hash(pw, Base64.decode(s, Base64.NO_WRAP));
        return MessageDigest.isEqual(expected, actual);
    }

    Set<String> locked() {
        return new HashSet<>(sp.getStringSet(K_LOCKED, new HashSet<String>()));
    }

    void setLocked(Set<String> set) {
        sp.edit().putStringSet(K_LOCKED, new HashSet<>(set)).apply();
    }

    private static byte[] hash(String pw, byte[] salt) {
        try {
            SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return f.generateSecret(new PBEKeySpec(pw.toCharArray(), salt, 100000, 256)).getEncoded();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
