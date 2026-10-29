package com.ecogrid.matching.repository;

import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.entity.TradeStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.List;

public interface TradeRepository extends JpaRepository<Trade, UUID> {

    List<Trade> findByTradeStatus(TradeStatus status);
}
