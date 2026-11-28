package com.ecogrid.matching.repository;

import com.ecogrid.matching.entity.Listing;
import com.ecogrid.matching.entity.ListingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface ListingRepository extends JpaRepository<Listing, UUID> {

    List<Listing> findByStatus(ListingStatus status);

    List<Listing> findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(ListingStatus status, BigDecimal maxPrice);

    /**
     * Price-time priority candidates for a buy order: cheapest first, oldest
     * first among equal prices, excluding the buyer's own listings. Returns IDs
     * only, so the entity is first loaded by {@link #findByIdWithLock} and its
     * state is read under the row lock (never a stale cached copy).
     */
    @Query("""
            SELECT l.listingId FROM Listing l
            WHERE l.status IN :statuses AND l.pricePerUnit <= :maxPrice
              AND l.sellerId <> :buyerId AND l.availableAmount > 0
            ORDER BY l.pricePerUnit ASC, l.createdAt ASC""")
    List<UUID> findCandidateIds(@Param("statuses") Collection<ListingStatus> statuses,
                                @Param("maxPrice") BigDecimal maxPrice,
                                @Param("buyerId") UUID buyerId);

    List<Listing> findByStatusIn(Collection<ListingStatus> statuses);

    List<Listing> findBySellerIdOrderByCreatedAtDesc(UUID sellerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Listing l WHERE l.listingId = :id")
    Optional<Listing> findByIdWithLock(@Param("id") UUID id);
}
