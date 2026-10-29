package com.ecogrid.matching.repository;

import com.ecogrid.matching.entity.Listing;
import com.ecogrid.matching.entity.ListingStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.math.BigDecimal;
import java.util.List;

public interface ListingRepository extends JpaRepository<Listing, UUID> {

    List<Listing> findByStatus(ListingStatus status);

    List<Listing> findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(ListingStatus status, BigDecimal maxPrice);
}
