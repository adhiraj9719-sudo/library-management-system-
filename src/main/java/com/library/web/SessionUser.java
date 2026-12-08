package com.library.web;

import com.library.model.Person;

/** What the HTTP session remembers about a signed-in user. Never contains the password hash. */
public record SessionUser(int id, String name, String email, String role) {

    public static SessionUser of(Person p) {
        return new SessionUser(p.getId(), p.getName(), p.getEmail(), p.getRole());
    }

    public boolean isLibrarian() {
        return Person.ROLE_LIBRARIAN.equals(role);
    }

    public boolean isMember() {
        return Person.ROLE_MEMBER.equals(role);
    }
}
