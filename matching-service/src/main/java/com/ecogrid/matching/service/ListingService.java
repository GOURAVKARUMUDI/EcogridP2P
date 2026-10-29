package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.CreateListingRequest;
import com.ecogrid.matching.dto.ListingResponse;
import com.ecogrid.matching.entity.Listing;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.repository.ListingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional(readOnly = true)
    public List<ListingResponse> activeListings() {
        return listingRepository.findByStatus(ListingStatus.ACTIVE).stream()
                .sorted(Comparator.comparing(Listing::getPricePerUnit))
                .map(this::toResponse)
                .toList();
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
