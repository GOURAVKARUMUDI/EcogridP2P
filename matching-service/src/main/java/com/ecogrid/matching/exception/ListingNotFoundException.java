package com.ecogrid.matching.exception;

public class ListingNotFoundException extends RuntimeException {

    public ListingNotFoundException(Object id) {
        super("No listing found with id " + id);
    }
}
