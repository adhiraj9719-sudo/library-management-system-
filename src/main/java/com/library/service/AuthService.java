package com.library.service;

import com.library.dao.UserDAO;
import com.library.exception.AccountLockedException;
import com.library.exception.AuthenticationException;
import com.library.exception.LibraryException;
import com.library.exception.ValidationException;
import com.library.model.Librarian;
import com.library.model.Member;
import com.library.model.Person;
import com.library.security.LoginAttemptTracker;
import com.library.security.PasswordHasher;
import com.library.security.PasswordPolicy;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Sign-in, registration and password changes, with the password rules and lockout applied in one place. */
public class AuthService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserDAO users;
    private final PasswordHasher hasher;
    private final LoginAttemptTracker attempts;
    private final int lockoutMinutes;
    /** Verified when the email is unknown, so "no such account" takes as long as "wrong password". */
    private final String decoyHash;

    public AuthService(UserDAO users, PasswordHasher hasher, LoginAttemptTracker attempts, int lockoutMinutes) {
        this.users = users;
        this.hasher = hasher;
        this.attempts = attempts;
        this.lockoutMinutes = lockoutMinutes;
        this.decoyHash = hasher.hash("decoy-password-never-used");
    }

    public Person login(String email, String password) throws LibraryException {
        String key = normalise(email);
        if (attempts.isLocked(key)) {
            throw locked();
        }
        Optional<Person> found = users.findByEmail(key);
        String stored = found.map(Person::getPasswordHash).orElse(decoyHash);
        boolean passwordOk = hasher.verify(password == null ? "" : password, stored);
        if (!passwordOk || found.isEmpty()) {
            if (attempts.recordFailure(key)) {
                throw locked();
            }
            throw new AuthenticationException("Invalid email or password.");
        }
        attempts.recordSuccess(key);
        Person person = found.get();
        if (hasher.needsUpgrade(person.getPasswordHash())) {
            upgradeHash(person, password);
        }
        return person;
    }

    public Member registerMember(String name, String email, String password) throws LibraryException {
        String cleanName = requireName(name);
        String cleanEmail = requireEmail(email);
        requireStrong(password, cleanName, cleanEmail);
        requireUnusedEmail(cleanEmail);
        Member member = new Member(0, cleanName, cleanEmail, hasher.hash(password));
        member.setId(users.add(member));
        return member;
    }

    public Librarian createLibrarian(String name, String email, String password) throws LibraryException {
        String cleanName = requireName(name);
        String cleanEmail = requireEmail(email);
        requireStrong(password, cleanName, cleanEmail);
        requireUnusedEmail(cleanEmail);
        Librarian librarian = new Librarian(0, cleanName, cleanEmail, hasher.hash(password));
        librarian.setId(users.add(librarian));
        return librarian;
    }

    public void changePassword(int userId, String currentPassword, String newPassword) throws LibraryException {
        Person person = users.findById(userId).orElseThrow(() -> new LibraryException("Account not found."));
        if (!hasher.verify(currentPassword == null ? "" : currentPassword, person.getPasswordHash())) {
            throw new AuthenticationException("Your current password is not correct.");
        }
        requireStrong(newPassword, person.getName(), person.getEmail());
        if (hasher.verify(newPassword, person.getPasswordHash())) {
            throw new ValidationException("Choose a new password that is different from your current one.");
        }
        users.updatePasswordHash(userId, hasher.hash(newPassword));
    }

    public void updateProfile(int userId, String name, String email) throws LibraryException {
        Person person = users.findById(userId).orElseThrow(() -> new LibraryException("Account not found."));
        String cleanName = requireName(name);
        String cleanEmail = requireEmail(email);
        Optional<Person> other = users.findByEmail(cleanEmail);
        if (other.isPresent() && other.get().getId() != userId) {
            throw new ValidationException("Another account already uses that email address.");
        }
        person.setName(cleanName);
        person.setEmail(cleanEmail);
        users.update(person);
    }

    private void upgradeHash(Person person, String password) {
        try {
            users.updatePasswordHash(person.getId(), hasher.hash(password));
        } catch (LibraryException e) {
            // The user is signed in either way; the upgrade will be tried again next time.
        }
    }

    private AccountLockedException locked() {
        return new AccountLockedException("Too many failed sign-in attempts. Try again in about "
                + lockoutMinutes + " minutes.");
    }

    private void requireUnusedEmail(String email) throws LibraryException {
        if (users.findByEmail(email).isPresent()) {
            throw new ValidationException("An account with that email already exists.");
        }
    }

    private static void requireStrong(String password, String name, String email) throws ValidationException {
        Optional<String> problem = PasswordPolicy.check(password, name, email);
        if (problem.isPresent()) {
            throw new ValidationException(problem.get());
        }
    }

    private static String requireName(String name) throws ValidationException {
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty() || clean.length() > 100) {
            throw new ValidationException("Enter a name of up to 100 characters.");
        }
        return clean;
    }

    private static String requireEmail(String email) throws ValidationException {
        String clean = normalise(email);
        if (clean.length() > 150 || !EMAIL.matcher(clean).matches()) {
            throw new ValidationException("Enter a valid email address.");
        }
        return clean;
    }

    private static String normalise(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
