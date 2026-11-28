package com.ecogrid.prosumer.controller;

import com.ecogrid.prosumer.dto.AuthResponse;
import com.ecogrid.prosumer.dto.LoginRequest;
import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.dto.RegisterRequest;
import com.ecogrid.prosumer.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Public authentication endpoints — the only endpoints in the entire platform
 * that do not require a JWT. FR-01 (registration), FR-02 (login/JWT issuance).
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Registration and login — issues JWTs")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new PROSUMER or BUYER account (ADMIN/OPERATOR accounts are admin-provisioned)")
    @SecurityRequirements
    public ResponseEntity<ProsumerResponse> register(@Valid @RequestBody RegisterRequest request) {
        ProsumerResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate and receive a signed JWT")
    @SecurityRequirements
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
