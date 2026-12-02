package hotel.auth;

import hotel.util.Validator;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Salted SHA-256 password hashing.
 *
 * <p>The stored format is lower-case hexadecimal: 32 characters for the salt
 * and 64 characters for the hash. Plain-text passwords are never stored.</p>
 */
public final class PasswordUtil {

    private static final int SALT_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private PasswordUtil() {
        // Utility class.
    }

    /**
     * Generates a random 16-byte salt as 32 lower-case hexadecimal characters.
     *
     * @return salt text
     */
    public static String generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return HEX.formatHex(salt);
    }

    /**
     * Hashes {@code salt + password} with SHA-256.
     *
     * @param password plain-text password
     * @param salt     salt text
     * @return 64 lower-case hexadecimal characters
     */
    public static String hashPassword(String password, String salt) {
        String validPassword = Validator.requireNonBlank(password, "Password");
        String validSalt = Validator.requireNonBlank(salt, "Salt");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(validSalt.getBytes(StandardCharsets.UTF_8));
            byte[] hash = digest.digest(validPassword.getBytes(StandardCharsets.UTF_8));
            return HEX.formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available in this Java runtime.",
                    exception);
        }
    }

    /**
     * Verifies a password against a stored hash in constant time.
     *
     * @param password   plain-text password
     * @param salt       salt text
     * @param storedHash stored hash text
     * @return {@code true} when the password matches
     */
    public static boolean verifyPassword(String password, String salt, String storedHash) {
        if (password == null || password.isBlank()
                || salt == null || salt.isBlank()
                || storedHash == null || storedHash.isBlank()) {
            return false;
        }
        String computed = hashPassword(password, salt);
        return MessageDigest.isEqual(
                computed.getBytes(StandardCharsets.UTF_8),
                storedHash.getBytes(StandardCharsets.UTF_8));
    }
}
