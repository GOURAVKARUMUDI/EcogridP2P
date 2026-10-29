package com.ecogrid.prosumer.service;

import com.ecogrid.prosumer.dto.AuthResponse;
import com.ecogrid.prosumer.dto.LoginRequest;
import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.dto.RegisterRequest;
import com.ecogrid.prosumer.entity.AuditEventType;
import com.ecogrid.prosumer.entity.Prosumer;
import com.ecogrid.prosumer.entity.ProsumerStatus;
import com.ecogrid.prosumer.entity.Role;
import com.ecogrid.prosumer.exception.DuplicateEmailException;
import com.ecogrid.prosumer.exception.InvalidCredentialsException;
import com.ecogrid.prosumer.exception.InvalidSelfRegistrationRoleException;
import com.ecogrid.prosumer.exception.SuspendedAccountException;
import com.ecogrid.prosumer.mapper.ProsumerMapper;
import com.ecogrid.prosumer.repository.ProsumerRepository;
import com.ecogrid.prosumer.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class AuthService {

    /** Roles a caller may request through public self-registration. */
    private static final Set<Role> SELF_REGISTERABLE_ROLES = Set.of(Role.PROSUMER, Role.BUYER);

    private final ProsumerRepository prosumerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ProsumerMapper prosumerMapper;
    private final AuditLogService auditLogService;

    public AuthService(ProsumerRepository prosumerRepository,
                        PasswordEncoder passwordEncoder,
                        JwtService jwtService,
                        ProsumerMapper prosumerMapper,
                        AuditLogService auditLogService) {
        this.prosumerRepository = prosumerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.prosumerMapper = prosumerMapper;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ProsumerResponse register(RegisterRequest request) {
        if (!SELF_REGISTERABLE_ROLES.contains(request.getAccountType())) {
            throw new InvalidSelfRegistrationRoleException();
        }
        if (prosumerRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateEmailException(request.getEmail());
        }

        Prosumer prosumer = new Prosumer();
        prosumer.setName(request.getName());
        prosumer.setEmail(request.getEmail());
        // Passwords are ALWAYS hashed before persistence — never stored in plaintext.
        prosumer.setPassword(passwordEncoder.encode(request.getPassword()));
        prosumer.setGridNodeId(request.getGridNodeId());
        prosumer.setRole(request.getAccountType());
        prosumer.setStatus(ProsumerStatus.ACTIVE);

        Prosumer saved = prosumerRepository.save(prosumer);
        auditLogService.record(AuditEventType.REGISTER, saved.getEmail(), saved.getProsumerId(),
                "PROSUMER", String.valueOf(saved.getProsumerId()), "Self-registered as " + saved.getRole());
        return prosumerMapper.toResponse(saved);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        Prosumer prosumer = prosumerRepository.findByEmail(request.getEmail()).orElse(null);

        if (prosumer == null || !passwordEncoder.matches(request.getPassword(), prosumer.getPassword())) {
            auditLogService.record(AuditEventType.LOGIN_FAILURE, request.getEmail(), null,
                    "PROSUMER", null, "Invalid email or password");
            throw new InvalidCredentialsException();
        }

        if (prosumer.getStatus() != ProsumerStatus.ACTIVE) {
            auditLogService.record(AuditEventType.LOGIN_FAILURE, prosumer.getEmail(), prosumer.getProsumerId(),
                    "PROSUMER", String.valueOf(prosumer.getProsumerId()), "Account status is " + prosumer.getStatus());
            throw new SuspendedAccountException();
        }

        JwtService.GeneratedToken token = jwtService.generateToken(prosumer);
        auditLogService.record(AuditEventType.LOGIN_SUCCESS, prosumer.getEmail(), prosumer.getProsumerId(),
                "PROSUMER", String.valueOf(prosumer.getProsumerId()), "Role " + prosumer.getRole());
        return new AuthResponse(token.token(), token.expiresAt(), prosumerMapper.toResponse(prosumer));
    }
}
