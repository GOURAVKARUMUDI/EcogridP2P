package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.CreateListingRequest;
import com.ecogrid.matching.dto.ListingResponse;
import com.ecogrid.matching.dto.UpdateListingRequest;
import com.ecogrid.matching.entity.Listing;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.exception.InvalidTradeStateTransitionException;
import com.ecogrid.matching.exception.ListingNotFoundException;
import com.ecogrid.matching.repository.ListingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class ListingService {

    private final ListingRepository listingRepository;

    public ListingService(ListingRepository listingRepository) {
        this.listingRepository = listingRepository;
    }

    @Transactional
    public ListingResponse create(CreateListingRequest request) {
        Listing listing = new Listing();
        listing.setSellerId(request.getSellerId());
        listing.setEnergyAmount(request.getEnergyAmount());
        listing.setAvailableAmount(request.getEnergyAmount());
        listing.setPricePerUnit(request.getPricePerUnit());
        listing.setStatus(ListingStatus.ACTIVE);

        return toResponse(listingRepository.save(listing));
    }

    /** Open listings (ACTIVE and PARTIALLY_FILLED), cheapest first, optionally filtered by price range. */
    @Transactional(readOnly = true)
    public List<ListingResponse> openListings(BigDecimal minPrice, BigDecimal maxPrice) {
        return listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES).stream()
                .filter(l -> minPrice == null || l.getPricePerUnit().compareTo(minPrice) >= 0)
                .filter(l -> maxPrice == null || l.getPricePerUnit().compareTo(maxPrice) <= 0)
                .sorted(Comparator.comparing(Listing::getPricePerUnit).thenComparing(Listing::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::toResponse)
                .toList();
    }

    /** @deprecated kept for older callers; use {@link #openListings}. */
    @Deprecated
    @Transactional(readOnly = true)
    public List<ListingResponse> activeListings() {
        return openListings(null, null);
    }

    /** Every listing a seller ever published, any status, newest first. */
    @Transactional(readOnly = true)
    public List<ListingResponse> sellerListings(UUID sellerId) {
        return listingRepository.findBySellerIdOrderByCreatedAtDesc(sellerId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ListingResponse findById(UUID id) {
        return toResponse(getOrThrow(id));
    }

    /**
     * Changes the asking price of an open listing. Trades already matched keep
     * the clearing price they were matched at, so history stays accurate.
     */
    @Transactional
    public ListingResponse updatePrice(UUID id, UpdateListingRequest request) {
        Listing listing = listingRepository.findByIdWithLock(id).orElseThrow(() -> new ListingNotFoundException(id));
        requireOpen(listing);
        listing.setPricePerUnit(request.getPricePerUnit());
        return toResponse(listingRepository.save(listing));
    }

    /** Withdraws the unsold remainder. Soft delete: the row stays for trade history. */
    @Transactional
    public void cancel(UUID id) {
        Listing listing = listingRepository.findByIdWithLock(id).orElseThrow(() -> new ListingNotFoundException(id));
        requireOpen(listing);
        listing.setStatus(ListingStatus.CANCELLED);
        listingRepository.save(listing);
    }

    private void requireOpen(Listing listing) {
        if (!MatchingEngine.OPEN_STATUSES.contains(listing.getStatus())) {
            throw new InvalidTradeStateTransitionException(
                    "Listing " + listing.getListingId() + " is " + listing.getStatus() + " and can no longer be changed");
        }
    }

    private Listing getOrThrow(UUID id) {
        return listingRepository.findById(id).orElseThrow(() -> new ListingNotFoundException(id));
    }

    private ListingResponse toResponse(Listing listing) {
        return new ListingResponse(
                listing.getListingId(),
                listing.getSellerId(),
                listing.getEnergyAmount(),
                listing.getAvailableAmount(),
                listing.getPricePerUnit(),
                listing.getStatus(),
                listing.getCreatedAt());
    }
}
