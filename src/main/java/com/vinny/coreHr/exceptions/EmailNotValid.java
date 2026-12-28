package com.vinny.coreHr.exceptions;

public class EmailNotValid extends RuntimeException {
    public EmailNotValid() {
        super("Please enter a valid email");
    }
}
