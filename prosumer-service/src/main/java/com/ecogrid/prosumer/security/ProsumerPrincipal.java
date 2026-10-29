package com.ecogrid.prosumer.security;

import com.ecogrid.prosumer.entity.Prosumer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.List;

/**
 * Spring Security principal backed by a {@link Prosumer}. Exposes the numeric
 * prosumer id so controllers/services can perform ownership checks
 * (e.g. "can this caller edit prosumer 42?").
 */
import java.util.UUID;
import java.util.List;

public class ProsumerPrincipal extends User {

    private final UUID prosumerId;

    public ProsumerPrincipal(Prosumer prosumer) {
        super(prosumer.getEmail(), prosumer.getPassword(), authorities(prosumer));
        this.prosumerId = prosumer.getProsumerId();
    }

    private static List<GrantedAuthority> authorities(Prosumer prosumer) {
        return List.of(new SimpleGrantedAuthority("ROLE_" + prosumer.getRole().name()));
    }

    public UUID getProsumerId() {
        return prosumerId;
    }
}
