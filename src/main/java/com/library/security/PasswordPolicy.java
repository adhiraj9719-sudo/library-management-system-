package com.library.security;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Password rules for every account in the system.
 *
 * <p>The policy follows the spirit of NIST SP 800-63B: length matters more than character-class
 * rules, so there is no "one capital and one symbol" requirement. Instead it blocks the passwords
 * attackers try first (common passwords, simple variations of them, repeated or sequential
 * characters, and anything built from the account holder's own name or email).
 *
 * <p>The 72-byte ceiling exists because BCrypt silently ignores everything after byte 72.
 * Accepting a longer password would give the user a false sense of how much of it is checked.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_BYTES = 72;

    /** Shown under password fields so the rules are visible before the user submits. */
    public static final String HINT = "Use at least " + MIN_LENGTH + " characters. Several unrelated words "
            + "make a strong, easy-to-remember password. Avoid common passwords and your name or email.";

    private static final int MIN_DISTINCT_CHARACTERS = 5;
    private static final int MIN_PERSONAL_TOKEN = 4;

    /** Lower-case, letters and digits only. Variants with trailing digits or symbols are caught too. */
    private static final Set<String> COMMON = Set.of(
            "password", "passw0rd", "passwort", "letmein", "welcome", "admin", "administrator", "root",
            "qwerty", "qwertyuiop", "qwertyuiopasdfghjkl", "asdfghjkl", "asdfghjk", "zxcvbnm", "qazwsx",
            "iloveyou", "monkey", "dragon", "football", "baseball", "basketball", "superman", "batman",
            "trustno1", "sunshine", "princess", "master", "shadow", "michael", "jennifer", "hunter",
            "freedom", "whatever", "starwars", "login", "changeme", "secret", "computer", "internet",
            "hello", "helloworld", "mustang", "access", "flower", "cheese", "summer", "winter", "ginger",
            "pepper", "charlie", "donald", "liverpool", "chelsea", "arsenal", "soccer", "hockey", "cricket",
            "default", "guest", "test", "testing", "temp", "temporary", "abc", "abcdef", "abcdefgh",
            "library", "librarian", "stacks", "books", "bookworm", "reader", "member", "demo",
            "1234567890", "123456789", "12345678", "0123456789", "1q2w3e4r", "1q2w3e4r5t", "1qaz2wsx",
            "zaq12wsx", "123qwe", "qwe123", "111111", "000000", "123123", "654321", "666666", "121212",
            "password1", "pass", "passphrase", "iloveyou2", "trustno", "lovely", "ninja", "azerty");

    private PasswordPolicy() {
    }

    /**
     * Checks a candidate password.
     *
     * @param password the candidate, never logged or stored by this method
     * @param name     the account holder's display name, may be null
     * @param email    the account holder's email address, may be null
     * @return the first problem found as a sentence the user can act on, or empty if it is acceptable
     */
    public static Optional<String> check(String password, String name, String email) {
        if (password == null || password.isEmpty()) {
            return Optional.of("Enter a password.");
        }
        if (password.codePointCount(0, password.length()) < MIN_LENGTH) {
            return Optional.of("Passwords need at least " + MIN_LENGTH + " characters.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return Optional.of("Passwords can be at most " + MAX_BYTES
                    + " bytes long (roughly " + MAX_BYTES + " characters, fewer with accented or non-Latin letters).");
        }
        if (password.isBlank() || isRepetitive(password)) {
            return Optional.of("That password is too repetitive. Mix in more different characters.");
        }
        if (isSequence(password)) {
            return Optional.of("That password is a simple sequence. Choose something less predictable.");
        }
        if (isCommon(password)) {
            return Optional.of("That password is too common. Try several unrelated words instead.");
        }
        if (containsPersonalInfo(password, name, email)) {
            return Optional.of("A password must not contain the account holder's name or email address.");
        }
        return Optional.empty();
    }

    /** True for strings such as "aaaaaaaaaa", "abababab" or "passwordpassword". */
    static boolean isRepetitive(String password) {
        int[] cps = password.codePoints().toArray();
        if (password.codePoints().distinct().count() < MIN_DISTINCT_CHARACTERS) {
            return true;
        }
        for (int unit = 1; unit <= cps.length / 2; unit++) {
            if (cps.length % unit != 0) {
                continue;
            }
            boolean repeats = true;
            for (int i = unit; i < cps.length && repeats; i++) {
                repeats = cps[i] == cps[i - unit];
            }
            if (repeats) {
                return true;
            }
        }
        return false;
    }

    /** True when every character is exactly one code point after (or before) the previous one. */
    static boolean isSequence(String password) {
        int[] cps = password.codePoints().toArray();
        int step = cps[1] - cps[0];
        if (Math.abs(step) != 1) {
            return false;
        }
        for (int i = 2; i < cps.length; i++) {
            if (cps[i] - cps[i - 1] != step) {
                return false;
            }
        }
        return true;
    }

    static boolean isCommon(String password) {
        String lower = password.toLowerCase(Locale.ROOT);
        if (COMMON.contains(alphanumeric(lower))) {
            return true;
        }
        // "P@ssw0rd!" and "Welcome2026": drop trailing digits/symbols, undo common letter swaps.
        String stripped = lower.replaceAll("(?U)[\\d\\W_]+$", "");
        if (stripped.isEmpty()) {
            return false;
        }
        return COMMON.contains(alphanumeric(undoLeetSpeak(stripped)));
    }

    private static boolean containsPersonalInfo(String password, String name, String email) {
        String haystack = alphanumeric(password.toLowerCase(Locale.ROOT));
        if (name != null) {
            for (String part : name.trim().split("\\s+")) {
                if (matchesToken(haystack, part)) {
                    return true;
                }
            }
        }
        if (email != null) {
            int at = email.indexOf('@');
            if (matchesToken(haystack, at >= 0 ? email.substring(0, at) : email)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesToken(String haystack, String raw) {
        String token = alphanumeric(raw.toLowerCase(Locale.ROOT));
        return token.length() >= MIN_PERSONAL_TOKEN && haystack.contains(token);
    }

    private static String undoLeetSpeak(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            switch (c) {
                case '@', '4' -> out.append('a');
                case '$', '5' -> out.append('s');
                case '0' -> out.append('o');
                case '3' -> out.append('e');
                case '7' -> out.append('t');
                case '!' -> out.append('i');
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    private static String alphanumeric(String s) {
        StringBuilder out = new StringBuilder(s.length());
        s.codePoints().filter(Character::isLetterOrDigit).forEach(out::appendCodePoint);
        return out.toString();
    }
}
