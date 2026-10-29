package com.ecogrid.prosumer.service;

import com.ecogrid.prosumer.dto.AuthResponse;
import com.ecogrid.prosumer.dto.LoginRequest;
import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.dto.RegisterRequest;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final UUID USER_UUID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Mock
    private ProsumerRepository prosumerRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private ProsumerMapper prosumerMapper;
    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private AuthService authService;

    private Prosumer prosumer;

    @BeforeEach
    void setUp() {
        prosumer = new Prosumer();
        prosumer.setProsumerId(USER_UUID);
        prosumer.setName("Anita Rao");
        prosumer.setEmail("anita@ecogrid.dev");
        prosumer.setPassword("hashed-password");
        prosumer.setGridNodeId("NODE-NLR-014");
        prosumer.setRole(Role.PROSUMER);
        prosumer.setStatus(ProsumerStatus.ACTIVE);
    }

    @Test
    void register_succeeds_whenEmailNotTaken() {
        RegisterRequest request = new RegisterRequest();
        request.setName("Anita Rao");
        request.setEmail("anita@ecogrid.dev");
        request.setPassword("StrongPass!123");
        request.setGridNodeId("NODE-NLR-014");
        request.setAccountType(Role.PROSUMER);

        when(prosumerRepository.existsByEmail("anita@ecogrid.dev")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass!123")).thenReturn("hashed-password");
        when(prosumerRepository.save(any(Prosumer.class))).thenReturn(prosumer);
        when(prosumerMapper.toResponse(prosumer)).thenReturn(
                new ProsumerResponse(USER_UUID, "Anita Rao", "anita@ecogrid.dev", "NODE-NLR-014",
                        Role.PROSUMER, ProsumerStatus.ACTIVE, Instant.now(), Instant.now()));

        ProsumerResponse response = authService.register(request);

        assertThat(response.getEmail()).isEqualTo("anita@ecogrid.dev");
        verify(prosumerRepository).save(any(Prosumer.class));
    }

    @Test
    void register_throwsDuplicateEmail_whenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("anita@ecogrid.dev");
        request.setName("Anita Rao");
        request.setPassword("StrongPass!123");
        request.setGridNodeId("NODE-NLR-014");
        request.setAccountType(Role.PROSUMER);

        when(prosumerRepository.existsByEmail("anita@ecogrid.dev")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateEmailException.class);

        verify(prosumerRepository, never()).save(any());
    }

    @Test
    void register_throwsInvalidSelfRegistrationRole_whenAccountTypeIsAdmin() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("attacker@example.com");
        request.setName("Attacker");
        request.setPassword("StrongPass!123");
        request.setGridNodeId("NODE-NLR-014");
        request.setAccountType(Role.ADMIN);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(InvalidSelfRegistrationRoleException.class);

        verify(prosumerRepository, never()).existsByEmail(any());
        verify(prosumerRepository, never()).save(any());
    }

    @Test
    void register_throwsInvalidSelfRegistrationRole_whenAccountTypeIsOperator() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("attacker@example.com");
        request.setName("Attacker");
        request.setPassword("StrongPass!123");
        request.setGridNodeId("NODE-NLR-014");
        request.setAccountType(Role.OPERATOR);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(InvalidSelfRegistrationRoleException.class);
    }

    @Test
    void login_succeeds_withCorrectPassword() {
        LoginRequest request = new LoginRequest();
        request.setEmail("anita@ecogrid.dev");
        request.setPassword("StrongPass!123");

        when(prosumerRepository.findByEmail("anita@ecogrid.dev")).thenReturn(Optional.of(prosumer));
        when(passwordEncoder.matches("StrongPass!123", "hashed-password")).thenReturn(true);
        when(jwtService.generateToken(prosumer))
                .thenReturn(new JwtService.GeneratedToken("signed.jwt.token", Instant.now().plusSeconds(3600)));
        when(prosumerMapper.toResponse(prosumer)).thenReturn(
                new ProsumerResponse(USER_UUID, "Anita Rao", "anita@ecogrid.dev", "NODE-NLR-014",
                        Role.PROSUMER, ProsumerStatus.ACTIVE, Instant.now(), Instant.now()));

        AuthResponse response = authService.login(request);

        assertThat(response.getToken()).isEqualTo("signed.jwt.token");
        assertThat(response.getProsumer().getEmail()).isEqualTo("anita@ecogrid.dev");
    }

    @Test
    void login_throwsInvalidCredentials_whenPasswordWrong() {
        LoginRequest request = new LoginRequest();
        request.setEmail("anita@ecogrid.dev");
        request.setPassword("wrong-password");

        when(prosumerRepository.findByEmail("anita@ecogrid.dev")).thenReturn(Optional.of(prosumer));
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void login_throwsInvalidCredentials_whenEmailNotFound() {
        LoginRequest request = new LoginRequest();
        request.setEmail("unknown@ecogrid.dev");
        request.setPassword("whatever");

        when(prosumerRepository.findByEmail("unknown@ecogrid.dev")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void login_throwsSuspendedAccountException_whenAccountDeactivated() {
        prosumer.setStatus(ProsumerStatus.DEACTIVATED);
        LoginRequest request = new LoginRequest();
        request.setEmail("anita@ecogrid.dev");
        request.setPassword("StrongPass!123");

        when(prosumerRepository.findByEmail("anita@ecogrid.dev")).thenReturn(Optional.of(prosumer));
        when(passwordEncoder.matches("StrongPass!123", "hashed-password")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(SuspendedAccountException.class);

        verify(jwtService, never()).generateToken(any());
    }
}
