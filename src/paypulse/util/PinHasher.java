package paypulse.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/** Turns a PIN into "salt:hash" (SHA-256 with a random salt) and checks a PIN against it. */
public final class PinHasher {

    private static final SecureRandom RANDOM = new SecureRandom();

    private PinHasher() { }

    /** A new salt every time, so two users with the same PIN get different stored values. */
    public static String hash(String pin) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt) + ":"
                + Base64.getEncoder().encodeToString(digest(salt, pin));
    }

    public static boolean matches(String pin, String stored) {
        if (pin == null || stored == null) {
            return false;
        }
        if (isLegacy(stored)) {
            return stored.equals(pin);          // old plain-text row or a hand-made test user
        }
        int colon = stored.indexOf(':');
        byte[] salt = Base64.getDecoder().decode(stored.substring(0, colon));
        byte[] expected = Base64.getDecoder().decode(stored.substring(colon + 1));
        return MessageDigest.isEqual(expected, digest(salt, pin));   // constant-time compare
    }

    /** True for a plain-text PIN (no ':'). PINs are digits only, so a real hash always has one. */
    public static boolean isLegacy(String stored) {
        return stored == null || !stored.contains(":");
    }

    private static byte[] digest(byte[] salt, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            return md.digest(pin.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}