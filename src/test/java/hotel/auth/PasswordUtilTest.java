package hotel.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordUtilTest {

    private static final String DEFAULT_ADMIN_SALT = "0123456789abcdef0123456789abcdef";
    private static final String DEFAULT_ADMIN_HASH =
            "7085c63043cdaba6840eec3928d8c8bd403d4075d7c3e4b27829710059411132";

    @Test
    void generatedSaltIsSixteenBytesOfLowercaseHex() {
        String salt = PasswordUtil.generateSalt();

        assertEquals(32, salt.length());
        assertTrue(salt.matches("[0-9a-f]{32}"));
    }

    @Test
    void hashIsDeterministicAndUsesSixtyFourLowercaseHexCharacters() {
        String salt = "00112233445566778899aabbccddeeff";

        String first = PasswordUtil.hashPassword("secret123", salt);
        String second = PasswordUtil.hashPassword("secret123", salt);

        assertEquals(first, second);
        assertEquals(64, first.length());
        assertTrue(first.matches("[0-9a-f]{64}"));
    }

    @Test
    void verificationAcceptsTheCorrectPassword() {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword("secret123", salt);

        assertTrue(PasswordUtil.verifyPassword("secret123", salt, hash));
    }

    @Test
    void verificationRejectsTheWrongPassword() {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword("secret123", salt);

        assertFalse(PasswordUtil.verifyPassword("secret124", salt, hash));
    }

    @Test
    void verificationRejectsBlankInputs() {
        assertFalse(PasswordUtil.verifyPassword("", "salt", "hash"));
        assertFalse(PasswordUtil.verifyPassword(null, "salt", "hash"));
        assertFalse(PasswordUtil.verifyPassword("secret", null, "hash"));
        assertFalse(PasswordUtil.verifyPassword("secret", "salt", null));
    }

    @Test
    void defaultAdminPasswordMatchesTheDocumentedHash() {
        assertTrue(PasswordUtil.verifyPassword(
                "admin123", DEFAULT_ADMIN_SALT, DEFAULT_ADMIN_HASH));
    }
}
