package com.ecogrid.prosumer.exception;

public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String email) {
        super("A prosumer with email '" + email + "' is already registered");
    }
}
