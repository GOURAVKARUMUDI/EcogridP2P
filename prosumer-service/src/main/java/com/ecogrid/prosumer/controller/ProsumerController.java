package com.ecogrid.prosumer.controller;

import com.ecogrid.prosumer.dto.AuditLogResponse;
import com.ecogrid.prosumer.dto.PageResponse;
import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.dto.RegisterRequest;
import com.ecogrid.prosumer.dto.UpdateProsumerRequest;
import com.ecogrid.prosumer.dto.UpdateStatusRequest;
import com.ecogrid.prosumer.security.AuthenticatedPrincipal;
import com.ecogrid.prosumer.service.AuditLogService;
import com.ecogrid.prosumer.service.ProsumerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.Set;

@RestController
@RequestMapping("/api/prosumers")
@Tag(name = "Prosumers", description = "Prosumer profile management and admin user administration")
public class ProsumerController {

    private static final Set<String> DIRECTORY_ROLES = Set.of("ADMIN", "OPERATOR");

    private final ProsumerService prosumerService;
    private final AuditLogService auditLogService;

    public ProsumerController(ProsumerService prosumerService, AuditLogService auditLogService) {
        this.prosumerService = prosumerService;
        this.auditLogService = auditLogService;
    }

    @GetMapping
    @Operation(summary = "List all prosumers, paginated (ADMIN/OPERATOR — platform user directory)")
    public ResponseEntity<PageResponse<ProsumerResponse>> findAll(Pageable pageable, Authentication authentication) {
        requireAnyRole(authentication, DIRECTORY_ROLES);
        return ResponseEntity.ok(PageResponse.from(prosumerService.findAll(pageable)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a prosumer by id (owner, ADMIN, or OPERATOR)")
    public ResponseEntity<ProsumerResponse> findById(@PathVariable UUID id, Authentication authentication) {
        requireOwnerOrAnyRole(authentication, id, DIRECTORY_ROLES);
        return ResponseEntity.ok(prosumerService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Create a prosumer account, including ADMIN/OPERATOR accounts (ADMIN only)")
    public ResponseEntity<ProsumerResponse> create(@Valid @RequestBody RegisterRequest request,
                                                     Authentication authentication) {
        AuthenticatedPrincipal actor = requireRole(authentication, "ADMIN");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(prosumerService.create(request, actor.email(), actor.prosumerId(), actor.role()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a prosumer profile (owner or ADMIN)")
    public ResponseEntity<ProsumerResponse> update(@PathVariable UUID id,
                                                      @Valid @RequestBody UpdateProsumerRequest request,
                                                      Authentication authentication) {
        AuthenticatedPrincipal actor = requireOwnerOrAdmin(authentication, id);
        return ResponseEntity.ok(prosumerService.update(id, request, actor.email(), actor.prosumerId(), actor.role()));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activate, suspend, or deactivate a prosumer account (ADMIN only)")
    public ResponseEntity<ProsumerResponse> updateStatus(@PathVariable UUID id,
                                                            @Valid @RequestBody UpdateStatusRequest request,
                                                            Authentication authentication) {
        AuthenticatedPrincipal actor = requireRole(authentication, "ADMIN");
        return ResponseEntity.ok(prosumerService.updateStatus(id, request, actor.email(), actor.prosumerId(), actor.role()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a prosumer (ADMIN)")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication authentication) {
        AuthenticatedPrincipal actor = requireRole(authentication, "ADMIN");
        prosumerService.delete(id, actor.email(), actor.prosumerId(), actor.role());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/admin/audit-logs")
    @Operation(summary = "Platform audit trail: auth events and admin actions (ADMIN only)")
    public ResponseEntity<PageResponse<AuditLogResponse>> auditLogs(
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {
        requireRole(authentication, "ADMIN");
        return ResponseEntity.ok(PageResponse.from(auditLogService.findAll(pageable)));
    }

    private AuthenticatedPrincipal requireRole(Authentication authentication, String role) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedPrincipal principal)
                || !role.equals(principal.role())) {
            throw new AccessDeniedException("Requires role " + role);
        }
        return principal;
    }

    private AuthenticatedPrincipal requireAnyRole(Authentication authentication, Set<String> roles) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedPrincipal principal)
                || !roles.contains(principal.role())) {
            throw new AccessDeniedException("Requires one of roles " + roles);
        }
        return principal;
    }

    private AuthenticatedPrincipal requireOwnerOrAdmin(Authentication authentication, UUID targetProsumerId) {
        return requireOwnerOrAnyRole(authentication, targetProsumerId, Set.of("ADMIN"));
    }

    private AuthenticatedPrincipal requireOwnerOrAnyRole(Authentication authentication, UUID targetProsumerId, Set<String> roles) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedPrincipal principal)) {
            throw new AccessDeniedException("Authentication required");
        }
        boolean isOwner = targetProsumerId.equals(principal.prosumerId());
        boolean hasPrivilegedRole = roles.contains(principal.role());
        if (!isOwner && !hasPrivilegedRole) {
            throw new AccessDeniedException("Only the owner or " + roles + " may perform this action");
        }
        return principal;
    }
}
