package com.fitness.platform.payment;

import com.fitness.platform.program.ProgramPurchase;
import com.fitness.platform.program.ProgramPurchaseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class PurchaseRefundService {
    private final ProgramPurchaseRepository purchaseRepository;
    private final PaymentTransactionRepository transactionRepository;

    public PurchaseRefundService(ProgramPurchaseRepository purchaseRepository,
                                 PaymentTransactionRepository transactionRepository) {
        this.purchaseRepository = purchaseRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public RefundRequest begin(long userId, long programId) {
        ProgramPurchase purchase = purchaseRepository.findActivePurchaseForUpdate(userId, programId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active purchase not found"));
        PaymentTransaction transaction = purchase.getPaymentTransaction();
        if (transaction == null || transaction.getStatus() != PaymentStatus.SUCCEEDED
                || transaction.getTelegramChargeId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Purchase cannot be refunded");
        }
        transaction.beginRefund();
        transactionRepository.saveAndFlush(transaction);
        return new RefundRequest(
                userId, programId, transaction.getUser().getTelegramUserId(), transaction.getTelegramChargeId()
        );
    }

    @Transactional
    public void complete(RefundRequest request) {
        ProgramPurchase purchase = purchaseRepository
                .findByUser_IdAndProgram_IdAndRevokedAtIsNull(request.userId(), request.programId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Purchase is no longer active"));
        PaymentTransaction transaction = purchase.getPaymentTransaction();
        if (transaction == null || transaction.getStatus() != PaymentStatus.REFUND_PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refund is not pending");
        }
        transaction.refund();
        purchase.revoke(Instant.now());
    }

    @Transactional
    public void cancel(RefundRequest request) {
        purchaseRepository.findByUser_IdAndProgram_IdAndRevokedAtIsNull(request.userId(), request.programId())
                .map(ProgramPurchase::getPaymentTransaction)
                .filter(transaction -> transaction.getStatus() == PaymentStatus.REFUND_PENDING)
                .ifPresent(PaymentTransaction::cancelRefund);
    }

    public record RefundRequest(long userId, long programId, long telegramUserId, String chargeId) {
    }
}
