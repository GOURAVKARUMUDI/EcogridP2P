package com.ecogrid.prosumer.exception;

/**
 * Thrown when {@code POST /api/auth/register} is used to request an ADMIN or
 * OPERATOR account. Those roles carry platform-control or cross-account
 * monitoring privileges and must be provisioned by an existing ADMIN via
 * {@code POST /api/prosumers}, never self-registered.
 */
public class InvalidSelfRegistrationRoleException extends RuntimeException {

    public InvalidSelfRegistrationRoleException() {
        super("accountType must be PROSUMER or BUYER for self-registration; ADMIN/OPERATOR accounts are provisioned by an administrator");
    }
}
