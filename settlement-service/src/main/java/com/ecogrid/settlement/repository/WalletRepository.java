package com.ecogrid.settlement.repository;

import com.ecogrid.settlement.entity.Wallet;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface WalletRepository extends JpaRepository<Wallet, UUID> {

    Optional<Wallet> findByOwnerId(UUID ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Wallet w WHERE w.ownerId = :ownerId")
    Optional<Wallet> findByOwnerIdForUpdate(@Param("ownerId") UUID ownerId);

    /** Creates the wallet if missing; a concurrent creator simply loses the race harmlessly. */
    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "INSERT INTO wallets (wallet_id, owner_id, balance, version, created_at, updated_at) "
            + "VALUES (gen_random_uuid(), :ownerId, 0, 0, now(), now()) ON CONFLICT (owner_id) DO NOTHING",
            nativeQuery = true)
    int createIfMissing(@Param("ownerId") UUID ownerId);
}
