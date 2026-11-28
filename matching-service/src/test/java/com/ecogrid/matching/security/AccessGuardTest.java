package com.ecogrid.matching.security;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccessGuardTest {

    private static final UUID SELLER = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID BUYER = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final UUID OTHER = UUID.fromString("33333333-3333-4333-8333-333333333333");

    @Test
    void sellerOwnerOrPlatformRole_enforcesAllBranches() {
        assertThatCode(() -> AccessGuard.requireSellerOwnerOrPlatformRole("ADMIN", OTHER, SELLER)).doesNotThrowAnyException();
        assertThatCode(() -> AccessGuard.requireSellerOwnerOrPlatformRole("OPERATOR", null, SELLER)).doesNotThrowAnyException();
        assertThatCode(() -> AccessGuard.requireSellerOwnerOrPlatformRole("PROSUMER", SELLER, SELLER)).doesNotThrowAnyException();

        assertThatThrownBy(() -> AccessGuard.requireSellerOwnerOrPlatformRole(null, SELLER, SELLER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireSellerOwnerOrPlatformRole("BUYER", SELLER, SELLER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireSellerOwnerOrPlatformRole("PROSUMER", null, SELLER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireSellerOwnerOrPlatformRole("PROSUMER", SELLER, null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireSellerOwnerOrPlatformRole("PROSUMER", OTHER, SELLER)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void buyerOwnerOrPlatformRole_enforcesAllBranches() {
        assertThatCode(() -> AccessGuard.requireBuyerOwnerOrPlatformRole("ADMIN", OTHER, BUYER)).doesNotThrowAnyException();
        assertThatCode(() -> AccessGuard.requireBuyerOwnerOrPlatformRole("BUYER", BUYER, BUYER)).doesNotThrowAnyException();
        assertThatCode(() -> AccessGuard.requireBuyerOwnerOrPlatformRole("PROSUMER", BUYER, BUYER)).doesNotThrowAnyException();

        assertThatThrownBy(() -> AccessGuard.requireBuyerOwnerOrPlatformRole(null, BUYER, BUYER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireBuyerOwnerOrPlatformRole("UNKNOWN", BUYER, BUYER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireBuyerOwnerOrPlatformRole("BUYER", null, BUYER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireBuyerOwnerOrPlatformRole("BUYER", BUYER, null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireBuyerOwnerOrPlatformRole("BUYER", OTHER, BUYER)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void tradePartySelfAndPlatformRole_enforceAllBranches() {
        assertThatCode(() -> AccessGuard.requireTradePartyOrPlatformRole("OPERATOR", OTHER, SELLER, BUYER)).doesNotThrowAnyException();
        assertThatCode(() -> AccessGuard.requireTradePartyOrPlatformRole("PROSUMER", SELLER, SELLER, BUYER)).doesNotThrowAnyException();
        assertThatCode(() -> AccessGuard.requireTradePartyOrPlatformRole("BUYER", BUYER, SELLER, BUYER)).doesNotThrowAnyException();
        assertThatThrownBy(() -> AccessGuard.requireTradePartyOrPlatformRole("BUYER", null, SELLER, BUYER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireTradePartyOrPlatformRole("BUYER", OTHER, null, null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireTradePartyOrPlatformRole("BUYER", OTHER, SELLER, BUYER)).isInstanceOf(ForbiddenException.class);

        assertThatCode(() -> AccessGuard.requireSelfOrPlatformRole("ADMIN", OTHER, SELLER)).doesNotThrowAnyException();
        assertThatCode(() -> AccessGuard.requireSelfOrPlatformRole("PROSUMER", SELLER, SELLER)).doesNotThrowAnyException();
        assertThatThrownBy(() -> AccessGuard.requireSelfOrPlatformRole(null, null, SELLER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireSelfOrPlatformRole("PROSUMER", SELLER, null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requireSelfOrPlatformRole("PROSUMER", OTHER, SELLER)).isInstanceOf(ForbiddenException.class);

        assertThatCode(() -> AccessGuard.requirePlatformRole("ADMIN")).doesNotThrowAnyException();
        assertThatCode(() -> AccessGuard.requirePlatformRole("OPERATOR")).doesNotThrowAnyException();
        assertThatThrownBy(() -> AccessGuard.requirePlatformRole(null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> AccessGuard.requirePlatformRole("BUYER")).isInstanceOf(ForbiddenException.class);
    }
}
