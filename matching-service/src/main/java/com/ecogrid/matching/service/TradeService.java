package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.TradeResponse;
import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.exception.InvalidTradeStateTransitionException;
import com.ecogrid.matching.exception.TradeNotFoundException;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.repository.ListingRepository;
import com.ecogrid.matching.repository.TradeRepository;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import java.util.UUID;

@Service
public class TradeService {

    private final TradeRepository tradeRepository;
    private final ListingRepository listingRepository;

    public TradeService(TradeRepository tradeRepository, ListingRepository listingRepository) {
        this.tradeRepository = tradeRepository;
        this.listingRepository = listingRepository;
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
        validateStateTransition(trade, newStatus);
        if (newStatus == TradeStatus.CANCELLED && trade.getTradeStatus() != TradeStatus.CANCELLED) {
            releaseReservedEnergy(trade);
        }
        trade.setTradeStatus(newStatus);
        return toResponse(tradeRepository.save(trade));
    }

    private void validateStateTransition(Trade trade, TradeStatus newStatus) {
        TradeStatus current = trade.getTradeStatus();
        if (current == newStatus) {
            return;
        }
        if (current == TradeStatus.SETTLED || current == TradeStatus.CANCELLED) {
            throw new InvalidTradeStateTransitionException(trade.getTradeId(), current, newStatus);
        }
        if (current == TradeStatus.MATCHED) {
            if (newStatus == TradeStatus.TRANSFER || newStatus == TradeStatus.SETTLED || newStatus == TradeStatus.CANCELLED) {
                return;
            }
        } else if (current == TradeStatus.TRANSFER) {
            if (newStatus == TradeStatus.SETTLED || newStatus == TradeStatus.CANCELLED) {
                return;
            }
        }
        throw new InvalidTradeStateTransitionException(trade.getTradeId(), current, newStatus);
    }

    /**
     * Compensation for a cancelled trade: the kWh it reserved go back to the
     * listing (unless the seller has since withdrawn the listing).
     */
    private void releaseReservedEnergy(Trade trade) {
        if (trade.getListingId() == null) {
            return;
        }
        listingRepository.findByIdWithLock(trade.getListingId()).ifPresent(listing -> {
            if (listing.getStatus() == ListingStatus.CANCELLED) {
                return;
            }
            BigDecimal restored = listing.getAvailableAmount().add(trade.getEnergyAmount()).min(listing.getEnergyAmount());
            listing.setAvailableAmount(restored);
            listing.setStatus(restored.compareTo(listing.getEnergyAmount()) == 0
                    ? ListingStatus.ACTIVE : ListingStatus.PARTIALLY_FILLED);
            listingRepository.save(listing);
        });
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
