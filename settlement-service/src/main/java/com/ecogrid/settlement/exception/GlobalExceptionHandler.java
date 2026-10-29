package com.ecogrid.settlement.exception;

import com.ecogrid.settlement.dto.ErrorResponse;
import com.ecogrid.settlement.security.ForbiddenException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleForbidden(ForbiddenException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "ACCESS_DENIED", ex.getMessage(), request);
    }

    @ExceptionHandler(SettlementNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleSettlementNotFound(SettlementNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "SETTLEMENT_NOT_FOUND", ex.getMessage(), request);
    }

    @ExceptionHandler(SettlementConflictException.class)
    public ResponseEntity<ErrorResponse> handleSettlementConflict(SettlementConflictException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "SETTLEMENT_CONFLICT", ex.getMessage(), request);
    }

    @ExceptionHandler(TradeNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleTradeNotFound(TradeNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "TRADE_NOT_FOUND", ex.getMessage(), request);
    }

    @ExceptionHandler(MatchingServiceUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleUnavailable(MatchingServiceUnavailableException ex, HttpServletRequest request) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .orElse("Validation failed");
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex, HttpServletRequest request) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred", request);
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String error, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(ErrorResponse.of(status.value(), error, message, request.getRequestURI()));
    }
}
