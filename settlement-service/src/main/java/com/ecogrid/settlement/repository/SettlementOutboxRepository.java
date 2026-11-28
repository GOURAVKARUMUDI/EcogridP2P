package com.ecogrid.settlement.repository;

import com.ecogrid.settlement.entity.SettlementOutbox;
import com.ecogrid.settlement.entity.SettlementOutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SettlementOutboxRepository extends JpaRepository<SettlementOutbox, UUID> {

    Optional<SettlementOutbox> findBySettlementId(UUID settlementId);

    Optional<SettlementOutbox> findByTradeId(UUID tradeId);

    List<SettlementOutbox> findTop20ByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
            SettlementOutboxStatus status, Instant now);
}
