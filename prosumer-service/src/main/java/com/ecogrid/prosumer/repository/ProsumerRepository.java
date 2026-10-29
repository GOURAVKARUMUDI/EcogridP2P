package com.ecogrid.prosumer.repository;

import com.ecogrid.prosumer.entity.Prosumer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;

public interface ProsumerRepository extends JpaRepository<Prosumer, UUID> {

    Optional<Prosumer> findByEmail(String email);

    boolean existsByEmail(String email);
}
