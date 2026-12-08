package com.library.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher(1000);

    @Test
    void hashesVerifyAndNeverContainThePassword() {
        String stored = hasher.hash("Maple-Orbit-731");
        assertTrue(stored.startsWith("pbkdf2_sha256$1000$"));
        assertFalse(stored.contains("Maple"));
        assertTrue(hasher.verify("Maple-Orbit-731", stored));
        assertFalse(hasher.verify("Maple-Orbit-732", stored));
        assertFalse(hasher.verify("", stored));
    }

    @Test
    void everyHashUsesItsOwnSalt() {
        assertNotEquals(hasher.hash("same-password-1"), hasher.hash("same-password-1"));
    }

    @Test
    void malformedOrMissingInputIsRejectedWithoutExceptions() {
        assertFalse(hasher.verify(null, "x"));
        assertFalse(hasher.verify("pw", null));
        for (String junk : new String[] {"", "plain-text", "pbkdf2_sha256$abc$AA$AA", "pbkdf2_sha256$0$AA$AA",
                "pbkdf2_sha256$1000$!!!$!!!", "pbkdf2_sha256$99999999999$AA$AA", "other$1000$AA$AA"}) {
            assertFalse(hasher.verify("pw", junk), junk);
        }
    }

    @Test
    void reviewOneSha256HashesStillWorkAndAreFlaggedForUpgrade() {
        String legacy = PasswordHasher.legacySha256("old-password-1");
        assertEquals(64, legacy.length());
        assertTrue(hasher.verify("old-password-1", legacy));
        assertTrue(hasher.verify("old-password-1", legacy.toUpperCase()));
        assertFalse(hasher.verify("wrong", legacy));
        assertTrue(hasher.needsUpgrade(legacy));
    }

    @Test
    void hashesWithFewerIterationsAreFlaggedButCurrentOnesAreNot() {
        String weak = new PasswordHasher(500).hash("Maple-Orbit-731");
        assertTrue(hasher.needsUpgrade(weak));
        assertTrue(hasher.verify("Maple-Orbit-731", weak), "an old hash must still verify");
        assertFalse(hasher.needsUpgrade(hasher.hash("Maple-Orbit-731")));
        assertFalse(new PasswordHasher(100).needsUpgrade(weak));
        assertFalse(hasher.needsUpgrade(null));
        assertFalse(hasher.needsUpgrade("garbage"));
    }

    @Test
    void rejectsNonsenseConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new PasswordHasher(0));
    }
}
