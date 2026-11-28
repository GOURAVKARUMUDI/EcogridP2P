package com.ecogrid.matching.contract;

import com.ecogrid.matching.controller.MatchingController;
import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.exception.GlobalExceptionHandler;
import com.ecogrid.matching.repository.ListingRepository;
import com.ecogrid.matching.repository.TradeRepository;
import com.ecogrid.matching.security.JwtAuthorizationFilter;
import com.ecogrid.matching.service.ListingService;
import com.ecogrid.matching.service.MatchingEngine;
import com.ecogrid.matching.service.TradeService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Base class for Spring Cloud Contract provider verification tests generated
 * from {@code src/test/resources/contracts/settlement/*.groovy}.
 *
 * Exercises the REAL {@link MatchingController}, REAL {@link JwtAuthorizationFilter},
 * REAL {@link GlobalExceptionHandler}, and REAL {@link TradeService} state machine
 * so generated stubs accurately reflect live provider behavior.
 */
public abstract class MatchingContractBase {

    public static final String CONTRACT_JWT_SECRET =
            "contract-test-shared-jwt-secret-key-at-least-32-bytes-long";
    public static final String CONTRACT_INTERNAL_TOKEN = "contract-test-internal-token";

    public static final UUID TRANSFER_TRADE_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    public static final UUID CANCELLED_TRADE_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    public static final UUID MISSING_TRADE_ID = UUID.fromString("99999999-9999-4999-8999-999999999999");
    public static final UUID LISTING_ID = UUID.fromString("33333333-3333-4333-8333-333333333333");
    public static final UUID SELLER_ID = UUID.fromString("44444444-4444-4444-8444-444444444444");
    public static final UUID BUYER_ID = UUID.fromString("55555555-5555-4555-8555-555555555555");

    @BeforeEach
    void setUpContractVerifier() {
        TradeRepository tradeRepository = mock(TradeRepository.class);
        ListingRepository listingRepository = mock(ListingRepository.class);

        Trade transferTrade = buildTrade(TRANSFER_TRADE_ID, TradeStatus.TRANSFER);
        Trade cancelledTrade = buildTrade(CANCELLED_TRADE_ID, TradeStatus.CANCELLED);

        when(tradeRepository.findById(TRANSFER_TRADE_ID)).thenReturn(Optional.of(transferTrade));
        when(tradeRepository.findByIdWithLock(TRANSFER_TRADE_ID)).thenReturn(Optional.of(transferTrade));
        when(tradeRepository.findById(CANCELLED_TRADE_ID)).thenReturn(Optional.of(cancelledTrade));
        when(tradeRepository.findByIdWithLock(CANCELLED_TRADE_ID)).thenReturn(Optional.of(cancelledTrade));
        when(tradeRepository.findById(MISSING_TRADE_ID)).thenReturn(Optional.empty());
        when(tradeRepository.findByIdWithLock(MISSING_TRADE_ID)).thenReturn(Optional.empty());
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        ListingService listingService = new ListingService(listingRepository);
        MatchingEngine matchingEngine = new MatchingEngine(listingRepository, tradeRepository);
        TradeService tradeService = new TradeService(tradeRepository, listingRepository);

        MatchingController controller = new MatchingController(
                listingService, matchingEngine, tradeService, CONTRACT_INTERNAL_TOKEN);
        JwtAuthorizationFilter authFilter = new JwtAuthorizationFilter(
                CONTRACT_JWT_SECRET, CONTRACT_INTERNAL_TOKEN);

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(authFilter)
                .build();

        RestAssuredMockMvc.mockMvc(mockMvc);
    }

    protected String buyerBearerToken() {
        var key = Keys.hmacShaKeyFor(CONTRACT_JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + Jwts.builder()
                .issuer("ecogrid-prosumer-service")
                .subject("buyer@ecogrid.dev")
                .claim("role", "BUYER")
                .claim("prosumerId", BUYER_ID.toString())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 300_000L))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    private Trade buildTrade(UUID tradeId, TradeStatus status) {
        Trade t = new Trade();
        t.setTradeId(tradeId);
        t.setListingId(LISTING_ID);
        t.setSellerId(SELLER_ID);
        t.setBuyerId(BUYER_ID);
        t.setEnergyAmount(new BigDecimal("10.000"));
        t.setClearingPrice(new BigDecimal("5.50"));
        t.setTradeStatus(status);
        return t;
    }
}
