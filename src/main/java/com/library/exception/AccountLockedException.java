package com.library.exception;

/** Too many failed sign-ins for this email address; it is temporarily locked. */
public class AccountLockedException extends AuthenticationException {
    private static final long serialVersionUID = 1L;


    public AccountLockedException(String message) {
        super(message);
    }
}
