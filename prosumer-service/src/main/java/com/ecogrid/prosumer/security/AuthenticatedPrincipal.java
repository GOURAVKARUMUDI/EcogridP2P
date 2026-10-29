package com.ecogrid.prosumer.security;

import org.springframework.security.core.GrantedAuthority;
import java.util.UUID;
import java.util.List;

public record AuthenticatedPrincipal(String email, UUID prosumerId, String role, List<GrantedAuthority> authorities) {
}
