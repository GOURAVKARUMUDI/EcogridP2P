package com.ecogrid.telemetry.exception;

public class NoTelemetryFoundException extends RuntimeException {

    public NoTelemetryFoundException(Object prosumerId) {
        super("No telemetry readings found for prosumer " + prosumerId);
    }
}
