package com.ecogrid.settlement.repository;

import com.ecogrid.settlement.entity.Settlement;
import com.ecogrid.settlement.entity.SettlementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

import java.util.UUID;

public interface SettlementRepository extends JpaRepository<Settlement, UUID> {

    Optional<Settlement> findByTradeId(UUID tradeId);

    Page<Settlement> findBySettlementStatus(SettlementStatus settlementStatus, Pageable pageable);
}
