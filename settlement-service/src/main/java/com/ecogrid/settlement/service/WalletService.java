package com.ecogrid.settlement.service;

import com.ecogrid.settlement.dto.WalletResponse;
import com.ecogrid.settlement.dto.WalletTransactionResponse;
import com.ecogrid.settlement.entity.Wallet;
import com.ecogrid.settlement.entity.WalletTransaction;
import com.ecogrid.settlement.entity.WalletTransactionType;
import com.ecogrid.settlement.exception.InsufficientBalanceException;
import com.ecogrid.settlement.repository.WalletRepository;
import com.ecogrid.settlement.repository.WalletTransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Simulated wallets and their append-only ledger. Every balance change takes
 * a row lock on the wallet ({@code SELECT ... FOR UPDATE}) and writes a ledger
 * line in the same local database transaction, so the balance always equals
 * the sum of its ledger lines and can never go negative.
 */
@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;

    public WalletService(WalletRepository walletRepository, WalletTransactionRepository transactionRepository) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public WalletResponse getOrCreate(UUID ownerId) {
        walletRepository.createIfMissing(ownerId);
        return toResponse(walletRepository.findByOwnerId(ownerId).orElseThrow());
    }

    @Transactional
    public Page<WalletTransactionResponse> transactions(UUID ownerId, Pageable pageable) {
        walletRepository.createIfMissing(ownerId);
        Wallet wallet = walletRepository.findByOwnerId(ownerId).orElseThrow();
        return transactionRepository.findByWalletIdOrderByCreatedAtDesc(wallet.getWalletId(), pageable).map(this::toResponse);
    }

    @Transactional
    public WalletResponse deposit(UUID ownerId, BigDecimal amount) {
        BigDecimal value = money(amount);
        Wallet wallet = lock(ownerId);
        wallet.setBalance(wallet.getBalance().add(value));
        walletRepository.save(wallet);
        record(wallet, WalletTransactionType.DEPOSIT, value, null, null, "Simulated deposit (no real payment)");
        return toResponse(wallet);
    }

    /**
     * Moves money buyer -> seller for one trade. Must run inside the caller's
     * transaction (settlement), so a failure anywhere rolls both legs back.
     * Wallets are locked in a fixed order (by owner id) to avoid deadlocks.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void transferForTrade(UUID buyerId, UUID sellerId, BigDecimal amount, UUID tradeId, UUID settlementId) {
        BigDecimal value = money(amount);
        boolean buyerFirst = buyerId.compareTo(sellerId) < 0;
        Wallet first = lock(buyerFirst ? buyerId : sellerId);
        Wallet second = lock(buyerFirst ? sellerId : buyerId);
        Wallet buyer = buyerFirst ? first : second;
        Wallet seller = buyerFirst ? second : first;

        if (buyer.getBalance().compareTo(value) < 0) {
            throw new InsufficientBalanceException(buyer.getBalance(), value);
        }
        buyer.setBalance(buyer.getBalance().subtract(value));
        seller.setBalance(seller.getBalance().add(value));
        walletRepository.save(buyer);
        walletRepository.save(seller);
        record(buyer, WalletTransactionType.DEBIT, value, tradeId, settlementId, "Payment for energy trade");
        record(seller, WalletTransactionType.CREDIT, value, tradeId, settlementId, "Proceeds from energy trade");
    }

    private Wallet lock(UUID ownerId) {
        walletRepository.createIfMissing(ownerId);
        return walletRepository.findByOwnerIdForUpdate(ownerId).orElseThrow();
    }

    private void record(Wallet wallet, WalletTransactionType type, BigDecimal amount, UUID tradeId,
                        UUID settlementId, String description) {
        WalletTransaction tx = new WalletTransaction();
        tx.setWalletId(wallet.getWalletId());
        tx.setType(type);
        tx.setAmount(amount);
        tx.setBalanceAfter(wallet.getBalance());
        tx.setTradeId(tradeId);
        tx.setSettlementId(settlementId);
        tx.setDescription(description);
        transactionRepository.save(tx);
    }

    private static BigDecimal money(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private WalletResponse toResponse(Wallet wallet) {
        return new WalletResponse(wallet.getWalletId(), wallet.getOwnerId(), wallet.getBalance(), "INR", true,
                wallet.getUpdatedAt());
    }

    private WalletTransactionResponse toResponse(WalletTransaction tx) {
        return new WalletTransactionResponse(tx.getTransactionId(), tx.getType(), tx.getAmount(), tx.getBalanceAfter(),
                tx.getTradeId(), tx.getSettlementId(), tx.getDescription(), tx.getCreatedAt());
    }
}
