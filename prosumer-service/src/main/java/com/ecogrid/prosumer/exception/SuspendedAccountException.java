package com.ecogrid.prosumer.exception;

/**
 * Thrown at login when an ADMIN has deactivated or suspended the account.
 * Without this check, the admin "deactivate user" control would be
 * cosmetic — the account could still authenticate and use every API.
 */
public class SuspendedAccountException extends RuntimeException {

    public SuspendedAccountException() {
        super("This account has been deactivated. Contact a platform administrator.");
    }
}
