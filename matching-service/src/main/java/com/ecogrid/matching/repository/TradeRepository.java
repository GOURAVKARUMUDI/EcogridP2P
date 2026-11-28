package com.ecogrid.matching.repository;

import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.entity.TradeStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

public interface TradeRepository extends JpaRepository<Trade, UUID> {

    List<Trade> findByTradeStatus(TradeStatus status);

    List<Trade> findByTradeStatusAndUpdatedAtBefore(TradeStatus status, Instant cutoff);

    Optional<Trade> findByBuyerIdAndIdempotencyKey(UUID buyerId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Trade t WHERE t.tradeId = :id")
    Optional<Trade> findByIdWithLock(@Param("id") UUID id);
}
