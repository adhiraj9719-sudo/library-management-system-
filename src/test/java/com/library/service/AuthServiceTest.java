package com.library.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.library.exception.AccountLockedException;
import com.library.exception.AuthenticationException;
import com.library.exception.LibraryException;
import com.library.exception.ValidationException;
import com.library.model.Member;
import com.library.model.Person;
import com.library.security.LoginAttemptTracker;
import com.library.security.PasswordHasher;
import com.library.support.FakeDaos;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    private static final String STRONG = "Maple-Orbit-731";

    private FakeDaos daos;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        daos = new FakeDaos();
        auth = new AuthService(daos.users, new PasswordHasher(1000),
                new LoginAttemptTracker(3, Duration.ofMinutes(15), Clock.systemUTC()), 15);
    }

    @Test
    void registeredMemberCanSignInAndTheEmailIsNormalised() throws LibraryException {
        Member m = auth.registerMember("  Ann Lee ", "  ANN@Example.com ", STRONG);
        assertEquals("ann@example.com", m.getEmail());
        assertEquals("Ann Lee", m.getName());
        Person signedIn = auth.login("Ann@example.COM", STRONG);
        assertEquals(m.getId(), signedIn.getId());
        assertEquals(Person.ROLE_MEMBER, signedIn.getRole());
    }

    @Test
    void passwordsAreStoredAsSaltedHashesOnly() throws LibraryException {
        Member m = auth.registerMember("Ann Lee", "ann@example.com", STRONG);
        String stored = daos.users.findById(m.getId()).orElseThrow().getPasswordHash();
        assertTrue(stored.startsWith("pbkdf2_sha256$"));
        assertFalse(stored.contains(STRONG));
    }

    @Test
    void wrongPasswordAndUnknownEmailLookIdentical() throws LibraryException {
        auth.registerMember("Ann Lee", "ann@example.com", STRONG);
        AuthenticationException wrong = assertThrows(AuthenticationException.class, () -> auth.login("ann@example.com", "nope"));
        AuthenticationException unknown = assertThrows(AuthenticationException.class, () -> auth.login("ghost@example.com", "nope"));
        assertEquals(wrong.getMessage(), unknown.getMessage());
        assertEquals("Invalid email or password.", wrong.getMessage());
    }

    @Test
    void accountLocksAfterRepeatedFailuresEvenForTheRightPassword() throws LibraryException {
        auth.registerMember("Ann Lee", "ann@example.com", STRONG);
        assertThrows(AuthenticationException.class, () -> auth.login("ann@example.com", "x1"));
        assertThrows(AuthenticationException.class, () -> auth.login("ann@example.com", "x2"));
        AccountLockedException locked = assertThrows(AccountLockedException.class, () -> auth.login("ann@example.com", "x3"));
        assertTrue(locked.getMessage().contains("15 minutes"));
        assertThrows(AccountLockedException.class, () -> auth.login("ann@example.com", STRONG));
    }

    @Test
    void unknownEmailsLockToo_soLockingRevealsNothing() {
        assertThrows(AuthenticationException.class, () -> auth.login("ghost@example.com", "a"));
        assertThrows(AuthenticationException.class, () -> auth.login("ghost@example.com", "b"));
        assertThrows(AccountLockedException.class, () -> auth.login("ghost@example.com", "c"));
    }

    @Test
    void successfulSignInClearsEarlierFailures() throws LibraryException {
        auth.registerMember("Ann Lee", "ann@example.com", STRONG);
        assertThrows(AuthenticationException.class, () -> auth.login("ann@example.com", "x1"));
        assertThrows(AuthenticationException.class, () -> auth.login("ann@example.com", "x2"));
        auth.login("ann@example.com", STRONG);
        assertThrows(AuthenticationException.class, () -> auth.login("ann@example.com", "x3"));
        assertThrows(AuthenticationException.class, () -> auth.login("ann@example.com", "x4"));
        auth.login("ann@example.com", STRONG); // still not locked
    }

    @Test
    void reviewOneSha256HashesMigrateAtFirstSignIn() throws LibraryException {
        Member legacy = daos.users.addMemberWithHash("Old User", "old@example.com", PasswordHasher.legacySha256("old-password-1"));
        auth.login("old@example.com", "old-password-1");
        String upgraded = daos.users.findById(legacy.getId()).orElseThrow().getPasswordHash();
        assertTrue(upgraded.startsWith("pbkdf2_sha256$1000$"), upgraded);
        auth.login("old@example.com", "old-password-1"); // and the new hash works
    }

    @Test
    void registrationEnforcesThePasswordPolicyAndInputRules() throws LibraryException {
        assertMessage("too common", () -> auth.registerMember("Ann Lee", "ann@example.com", "password123"));
        assertMessage("at least 10", () -> auth.registerMember("Ann Lee", "ann@example.com", "short"));
        assertMessage("name or email", () -> auth.registerMember("Hana Lindqvist", "h@example.com", "lindqvist-Quartz-9"));
        assertMessage("valid email", () -> auth.registerMember("Ann Lee", "not-an-email", STRONG));
        assertMessage("name", () -> auth.registerMember("   ", "ann@example.com", STRONG));
        auth.registerMember("Ann Lee", "ann@example.com", STRONG);
        assertMessage("already exists", () -> auth.registerMember("Ann Two", "ANN@example.com", STRONG));
    }

    @Test
    void changePasswordNeedsTheCurrentOneAndAStrongDifferentOne() throws LibraryException {
        Member m = auth.registerMember("Ann Lee", "ann@example.com", STRONG);
        assertThrows(AuthenticationException.class, () -> auth.changePassword(m.getId(), "wrong", "Cedar-Falcon-482"));
        assertMessage("too common", () -> auth.changePassword(m.getId(), STRONG, "welcome12345"));
        assertMessage("different", () -> auth.changePassword(m.getId(), STRONG, STRONG));
        auth.changePassword(m.getId(), STRONG, "Cedar-Falcon-482");
        assertThrows(AuthenticationException.class, () -> auth.login("ann@example.com", STRONG));
        auth.login("ann@example.com", "Cedar-Falcon-482");
    }

    @Test
    void profileUpdatesRejectAnEmailAnotherAccountUses() throws LibraryException {
        Member a = auth.registerMember("Ann Lee", "ann@example.com", STRONG);
        auth.registerMember("Bob Ray", "bob@example.com", STRONG);
        assertMessage("already uses", () -> auth.updateProfile(a.getId(), "Ann Lee", "bob@example.com"));
        auth.updateProfile(a.getId(), "Ann L.", "ann.new@example.com");
        assertEquals("ann.new@example.com", daos.users.findById(a.getId()).orElseThrow().getEmail());
    }

    @Test
    void librarianAccountsGetTheLibrarianRole() throws LibraryException {
        auth.createLibrarian("Head Librarian", "admin@library.local", "Quill-Ledger-Test-42");
        assertEquals(Person.ROLE_LIBRARIAN, auth.login("admin@library.local", "Quill-Ledger-Test-42").getRole());
        assertTrue(daos.users.existsLibrarian());
    }

    private static void assertMessage(String part, org.junit.jupiter.api.function.Executable action) {
        ValidationException e = assertThrows(ValidationException.class, action);
        assertTrue(e.getMessage().contains(part), "expected \"" + part + "\" in: " + e.getMessage());
    }
}
