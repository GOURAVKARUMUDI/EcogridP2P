package com.ecogrid.prosumer.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "prosumers", indexes = {
        @Index(name = "idx_prosumer_email", columnList = "email", unique = true),
        @Index(name = "idx_prosumer_grid_node", columnList = "grid_node_id")
})
public class Prosumer {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "prosumer_id")
    private UUID prosumerId;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    /** BCrypt hash — never the raw password. */
    @Column(nullable = false)
    private String password;

    @Column(name = "grid_node_id", nullable = false, length = 100)
    private String gridNodeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role = Role.PROSUMER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProsumerStatus status = ProsumerStatus.ACTIVE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Prosumer() {
    }

    public UUID getProsumerId() {
        return prosumerId;
    }

    public void setProsumerId(UUID prosumerId) {
        this.prosumerId = prosumerId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getGridNodeId() {
        return gridNodeId;
    }

    public void setGridNodeId(String gridNodeId) {
        this.gridNodeId = gridNodeId;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public ProsumerStatus getStatus() {
        return status;
    }

    public void setStatus(ProsumerStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
