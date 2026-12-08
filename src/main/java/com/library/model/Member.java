package com.library.model;

public class Member extends Person {

    public Member(int id, String name, String email, String passwordHash) {
        super(id, name, email, passwordHash);
    }

    @Override
    public String getRole() {
        return ROLE_MEMBER;
    }
}
