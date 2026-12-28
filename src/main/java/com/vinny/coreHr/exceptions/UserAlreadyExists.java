package com.vinny.coreHr.exceptions;

public class UserAlreadyExists extends RuntimeException {
    public UserAlreadyExists() {
        super("User already exists, try signing us instead");
    }
}
