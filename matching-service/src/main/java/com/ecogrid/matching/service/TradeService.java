package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.TradeResponse;
import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.exception.TradeNotFoundException;
import com.ecogrid.matching.repository.TradeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import java.util.UUID;

@Service
public class TradeService {

    private final TradeRepository tradeRepository;

    public TradeService(TradeRepository tradeRepository) {
        this.tradeRepository = tradeRepository;
    }

    @Transactional(readOnly = true)
    public List<TradeResponse> findAll(TradeStatus statusFilter, UUID ownerProsumerId) {
        List<Trade> trades = statusFilter == null
                ? tradeRepository.findAll()
                : tradeRepository.findByTradeStatus(statusFilter);
        return trades.stream()
                .filter(t -> ownerProsumerId == null
                        || ownerProsumerId.equals(t.getSellerId())
                        || ownerProsumerId.equals(t.getBuyerId()))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TradeResponse findById(UUID id) {
        return toResponse(getOrThrow(id));
    }

    @Transactional
    public TradeResponse updateStatus(UUID id, TradeStatus newStatus) {
        Trade trade = getOrThrow(id);
        trade.setTradeStatus(newStatus);
        return toResponse(tradeRepository.save(trade));
    }

    private Trade getOrThrow(UUID id) {
        Optional<Trade> trade = tradeRepository.findById(id);
        return trade.orElseThrow(() -> new TradeNotFoundException(id));
    }

    private TradeResponse toResponse(Trade trade) {
        return new TradeResponse(
                trade.getTradeId(), trade.getListingId(), trade.getSellerId(), trade.getBuyerId(),
                trade.getEnergyAmount(), trade.getClearingPrice(), trade.getTradeStatus(),
                trade.getCreatedAt(), trade.getUpdatedAt());
    }
}
