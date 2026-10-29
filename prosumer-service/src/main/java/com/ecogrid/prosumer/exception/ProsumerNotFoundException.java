package com.ecogrid.prosumer.exception;

public class ProsumerNotFoundException extends RuntimeException {

    public ProsumerNotFoundException(Object id) {
        super("No prosumer found with id " + id);
    }
}
