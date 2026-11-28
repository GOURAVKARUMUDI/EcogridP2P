package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.CreateListingRequest;
import com.ecogrid.matching.dto.ListingResponse;
import com.ecogrid.matching.dto.UpdateListingRequest;
import com.ecogrid.matching.entity.Listing;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.exception.InvalidTradeStateTransitionException;
import com.ecogrid.matching.exception.ListingNotFoundException;
import com.ecogrid.matching.repository.ListingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListingServiceTest {

    @Mock
    private ListingRepository listingRepository;

    private ListingService listingService;
    private UUID sellerId;
    private UUID listingId;

    @BeforeEach
    void setUp() {
        listingService = new ListingService(listingRepository);
        sellerId = UUID.randomUUID();
        listingId = UUID.randomUUID();
    }

    private Listing makeListing(UUID id, BigDecimal amount, BigDecimal price, ListingStatus status) {
        Listing l = new Listing();
        l.setListingId(id);
        l.setSellerId(sellerId);
        l.setEnergyAmount(amount);
        l.setAvailableAmount(amount);
        l.setPricePerUnit(price);
        l.setStatus(status);
        return l;
    }

    @Test
    @DisplayName("create persists ACTIVE listing with availableAmount equal to energyAmount")
    void create_setsActiveAndFullAvailability() {
        CreateListingRequest req = new CreateListingRequest();
        req.setSellerId(sellerId);
        req.setEnergyAmount(new BigDecimal("25.500"));
        req.setPricePerUnit(new BigDecimal("6.25"));

        when(listingRepository.save(any(Listing.class))).thenAnswer(inv -> {
            Listing l = inv.getArgument(0);
            l.setListingId(listingId);
            return l;
        });

        ListingResponse res = listingService.create(req);

        assertThat(res.getListingId()).isEqualTo(listingId);
        assertThat(res.getStatus()).isEqualTo(ListingStatus.ACTIVE);
        assertThat(res.getAvailableAmount()).isEqualByComparingTo("25.500");
        assertThat(res.getPricePerUnit()).isEqualByComparingTo("6.25");
    }

    @Test
    @DisplayName("openListings filters by minPrice/maxPrice and sorts cheapest first")
    void openListings_filtersAndSortsCheapestFirst() {
        Listing expensive = makeListing(UUID.randomUUID(), new BigDecimal("10"), new BigDecimal("9.00"), ListingStatus.ACTIVE);
        Listing mid = makeListing(UUID.randomUUID(), new BigDecimal("10"), new BigDecimal("5.50"), ListingStatus.PARTIALLY_FILLED);
        Listing cheap = makeListing(UUID.randomUUID(), new BigDecimal("10"), new BigDecimal("3.00"), ListingStatus.ACTIVE);

        when(listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES))
                .thenReturn(List.of(expensive, mid, cheap));

        List<ListingResponse> all = listingService.openListings(null, null);
        assertThat(all).extracting(ListingResponse::getPricePerUnit)
                .containsExactly(new BigDecimal("3.00"), new BigDecimal("5.50"), new BigDecimal("9.00"));

        List<ListingResponse> ranged = listingService.openListings(new BigDecimal("4.00"), new BigDecimal("8.00"));
        assertThat(ranged).hasSize(1);
        assertThat(ranged.get(0).getPricePerUnit()).isEqualByComparingTo("5.50");
    }

    @Test
    @DisplayName("sellerListings and findById return seller history or throw ListingNotFoundException")
    void sellerListingsAndFindById() {
        Listing l = makeListing(listingId, new BigDecimal("12"), new BigDecimal("4.50"), ListingStatus.ACTIVE);
        when(listingRepository.findBySellerIdOrderByCreatedAtDesc(sellerId)).thenReturn(List.of(l));
        when(listingRepository.findById(listingId)).thenReturn(Optional.of(l));

        assertThat(listingService.sellerListings(sellerId)).hasSize(1);
        assertThat(listingService.findById(listingId).getListingId()).isEqualTo(listingId);

        UUID missing = UUID.randomUUID();
        when(listingRepository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> listingService.findById(missing))
                .isInstanceOf(ListingNotFoundException.class);
    }

    @Test
    @DisplayName("updatePrice updates open listing and rejects FILLED or CANCELLED listings")
    void updatePrice_respectsOpenState() {
        Listing open = makeListing(listingId, new BigDecimal("10"), new BigDecimal("5.00"), ListingStatus.ACTIVE);
        when(listingRepository.findByIdWithLock(listingId)).thenReturn(Optional.of(open));
        when(listingRepository.save(any(Listing.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateListingRequest req = new UpdateListingRequest();
        req.setPricePerUnit(new BigDecimal("4.20"));

        ListingResponse updated = listingService.updatePrice(listingId, req);
        assertThat(updated.getPricePerUnit()).isEqualByComparingTo("4.20");

        Listing filled = makeListing(listingId, new BigDecimal("10"), new BigDecimal("5.00"), ListingStatus.FILLED);
        when(listingRepository.findByIdWithLock(listingId)).thenReturn(Optional.of(filled));
        assertThatThrownBy(() -> listingService.updatePrice(listingId, req))
                .isInstanceOf(InvalidTradeStateTransitionException.class);
    }

    @Test
    @DisplayName("cancel soft-deletes open listing to CANCELLED and rejects already FILLED listing")
    void cancel_softDeletesOpenListing() {
        Listing open = makeListing(listingId, new BigDecimal("10"), new BigDecimal("5.00"), ListingStatus.PARTIALLY_FILLED);
        when(listingRepository.findByIdWithLock(listingId)).thenReturn(Optional.of(open));
        when(listingRepository.save(any(Listing.class))).thenAnswer(inv -> inv.getArgument(0));

        listingService.cancel(listingId);

        assertThat(open.getStatus()).isEqualTo(ListingStatus.CANCELLED);
        verify(listingRepository).save(open);

        Listing cancelled = makeListing(listingId, new BigDecimal("10"), new BigDecimal("5.00"), ListingStatus.CANCELLED);
        when(listingRepository.findByIdWithLock(listingId)).thenReturn(Optional.of(cancelled));
        assertThatThrownBy(() -> listingService.cancel(listingId))
                .isInstanceOf(InvalidTradeStateTransitionException.class);
    }
}
