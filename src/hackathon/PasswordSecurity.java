package hackathon;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Password representation for new web/console accounts:
 * pbkdf2$iterations$base64salt$base64hash.
 * Existing coursework plaintext fixtures remain readable; the web login
 * upgrades a successfully authenticated legacy password before issuing a session.
 */
public final class PasswordSecurity {
    private static final int ITERATIONS = 210000;
    private PasswordSecurity() {}

    public static String hash(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return "pbkdf2$" + ITERATIONS + "$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(derive(password, salt, ITERATIONS));
    }

    public static boolean verify(String stored, String input) {
        if (stored == null || input == null) return false;
        if (!stored.startsWith("pbkdf2$")) {
            return MessageDigest.isEqual(stored.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        try {
            String[] p = stored.split("\\$");
            int rounds = Integer.parseInt(p[1]);
            if (rounds < 100000 || rounds > 1000000) return false;
            return MessageDigest.isEqual(Base64.getDecoder().decode(p[3]),
                    derive(input, Base64.getDecoder().decode(p[2]), rounds));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static byte[] derive(String password, byte[] salt, int rounds) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, rounds, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("Password security is unavailable.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
