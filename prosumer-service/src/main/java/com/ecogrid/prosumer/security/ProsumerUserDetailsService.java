package com.ecogrid.prosumer.security;

import com.ecogrid.prosumer.repository.ProsumerRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class ProsumerUserDetailsService implements UserDetailsService {

    private final ProsumerRepository prosumerRepository;

    public ProsumerUserDetailsService(ProsumerRepository prosumerRepository) {
        this.prosumerRepository = prosumerRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return prosumerRepository.findByEmail(email)
                .map(ProsumerPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("No prosumer found with email " + email));
    }
}
