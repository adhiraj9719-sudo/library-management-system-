package com.library.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Plain unit tests: no Spring context, so they run in milliseconds. */
class PasswordPolicyTest {

    private static Optional<String> check(String password) {
        return PasswordPolicy.check(password, "Jonathan Smith", "jon.smith@example.org");
    }

    private static void assertRejected(String password, String messagePart) {
        Optional<String> result = check(password);
        assertTrue(result.isPresent(), "expected rejection for: " + password);
        assertTrue(result.get().contains(messagePart),
                "expected \"" + messagePart + "\" in \"" + result.get() + "\" for: " + password);
    }

    /** A deterministic, non-repeating ASCII string of exactly the requested length. */
    private static String ascii(int length) {
        String alphabet = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        java.util.Random random = new java.util.Random(7);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return sb.toString();
    }

    private static void assertAccepted(String password) {
        Optional<String> result = check(password);
        assertTrue(result.isEmpty(), "expected acceptance for: " + password + " but got " + result);
    }

    @Test
    void rejectsMissingAndShortPasswords() {
        assertRejected(null, "Enter a password");
        assertRejected("", "Enter a password");
        assertRejected("Ab3-xy9Q!", "at least 10");   // 9 characters
        assertAccepted("Ab3-xy9Q!z");                  // 10 characters
    }

    @Test
    void measuresLengthInCharactersButCapsBytesForBcrypt() {
        assertAccepted(ascii(72));
        assertRejected(ascii(73), "at most 72 bytes");
        assertRejected("é".repeat(40), "at most 72 bytes"); // only 40 characters, but 80 bytes
    }

    @Test
    void rejectsCommonPasswordsAndTheirEasyVariations() {
        for (String weak : new String[] {"password123", "Password!!", "P@ssw0rd123", "Welcome2026",
                "iloveyou2020", "qwertyuiop", "LetMeIn!!!!", "admin12345", "Librarian2026"}) {
            assertRejected(weak, "too common");
        }
    }

    @Test
    void rejectsRepetitionAndSequences() {
        assertRejected("aaaaaaaaaa", "repetitive");
        assertRejected("abababababab", "repetitive");
        assertRejected("1234512345", "repetitive");
        assertRejected("          ", "repetitive");
        assertRejected("x9Lm-x9Lm-", "repetitive");
        assertRejected("passwordpassword", "repetitive");
    }

    @Test
    void rejectsSequentialRuns() {
        assertRejected("abcdefghijk", "sequence");
        assertRejected("9876543210", "sequence");
        assertRejected("klmnopqrst", "sequence");
    }

    @Test
    void rejectsPasswordsBuiltFromNameOrEmail() {
        assertRejected("Jonathan-Loves-Tea", "name or email");
        assertRejected("my-SMITH-Quartz-8", "name or email");
        assertRejected("jon.smith-Quartz-Lamp", "name or email");   // email local part, separators ignored
        assertRejected("Zebra-JONSMITH-42", "name or email");
    }

    @Test
    void shortNameFragmentsAreNotTreatedAsPersonalInfo() {
        // "Cy" and "cy@..." are too short to be meaningful matches.
        assertTrue(PasswordPolicy.check("Maple-Orbit-731", "Cy", "cy@example.com").isEmpty());
    }

    @Test
    void acceptsPassphrasesAndStrongRandomPasswords() {
        assertAccepted("correct horse battery staple");
        assertAccepted("Quartz-Lamp-Reed-8");
        assertAccepted("vK4#nQ9!rT2$wL");
        assertAccepted("пароль-Тюльпан-77");
    }

    @Test
    void toleratesMissingNameAndEmail() {
        assertTrue(PasswordPolicy.check("Quartz-Lamp-Reed-8", null, null).isEmpty());
        assertFalse(PasswordPolicy.check("password123", null, null).isEmpty());
    }

    @Test
    void generatedPasswordsAreStrongAndDifferent() {
        String a = PasswordGenerator.generate();
        String b = PasswordGenerator.generate();
        assertEquals(20, a.length());
        assertTrue(a.matches("[A-HJ-NP-Za-km-z2-9]{20}"), a);
        assertFalse(a.equals(b));
        assertTrue(PasswordPolicy.check(a, null, null).isEmpty());
    }
}
