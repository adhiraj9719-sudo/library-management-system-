package com.library.model;

/** A user of the system. The subclass decides the role, so callers can treat both kinds alike. */
public abstract class Person {

    public static final String ROLE_LIBRARIAN = "LIBRARIAN";
    public static final String ROLE_MEMBER = "MEMBER";

    private int id;
    private String name;
    private String email;
    private String passwordHash;

    protected Person(int id, String name, String email, String passwordHash) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    /** Polymorphic: overridden by each subclass. */
    public abstract String getRole();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    @Override
    public String toString() {
        return name + " <" + email + ">";
    }
}
