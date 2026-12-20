package com.fitness.platform.payment;

import com.fitness.platform.program.ProgramPurchase;
import com.fitness.platform.program.ProgramPurchaseRepository;
import com.fitness.platform.workout.WorkoutRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.Duration;

@Service
public class PurchaseRefundService {
    private final ProgramPurchaseRepository purchaseRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final WorkoutRepository workoutRepository;
    private final Duration refundWindow;
    private final int maxCompletedWorkouts;

    public PurchaseRefundService(ProgramPurchaseRepository purchaseRepository,
                                 PaymentTransactionRepository transactionRepository,
                                 WorkoutRepository workoutRepository,
                                 @Value("${app.payment.refund-window:PT48H}") Duration refundWindow,
                                 @Value("${app.payment.refund-max-completed-workouts:1}") int maxCompletedWorkouts) {
        this.purchaseRepository = purchaseRepository;
        this.transactionRepository = transactionRepository;
        this.workoutRepository = workoutRepository;
        if (refundWindow.isNegative() || refundWindow.isZero() || maxCompletedWorkouts < 0) {
            throw new IllegalArgumentException("Refund policy values must be valid");
        }
        this.refundWindow = refundWindow;
        this.maxCompletedWorkouts = maxCompletedWorkouts;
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
        Instant now = Instant.now();
        if (purchase.getPurchasedAt() == null || purchase.getPurchasedAt().plus(refundWindow).isBefore(now)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The refund window has expired");
        }
        if (workoutRepository.countCompletedByUserAndProgram(userId, programId) > maxCompletedWorkouts) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The refund limit has been reached after completed workouts");
        }
        transaction.beginRefund();
        transactionRepository.saveAndFlush(transaction);
        return new RefundRequest(
                userId, programId, transaction.getUser().getTelegramUserId(), transaction.getTelegramChargeId(),
                transaction.getId()
        );
    }

    @Transactional
    public void complete(RefundRequest request) {
        PaymentTransaction transaction = transactionRepository.findByIdForUpdate(request.transactionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
        if (transaction.getStatus() == PaymentStatus.REFUNDED) return;
        if (transaction.getStatus() != PaymentStatus.REFUND_PENDING
                || transaction.getRefundConfirmedAt() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refund is not pending");
        }
        ProgramPurchase purchase = purchaseRepository.findByPaymentTransaction_Id(request.transactionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Purchase is not linked to payment"));
        transaction.refund();
        if (purchase.getRevokedAt() == null) purchase.revoke(Instant.now());
    }

    @Transactional
    public void cancel(RefundRequest request) {
        cancelByTransactionId(request.transactionId());
    }

    @Transactional
    public void markTelegramRefundConfirmed(RefundRequest request) {
        transactionRepository.findByIdForUpdate(request.transactionId())
                .filter(transaction -> transaction.getStatus() == PaymentStatus.REFUND_PENDING)
                .ifPresent(transaction -> transaction.markRefundConfirmed(Instant.now()));
    }

    @Transactional(readOnly = true)
    public boolean isTelegramRefundConfirmed(long transactionId) {
        return transactionRepository.findById(transactionId)
                .map(PaymentTransaction::getRefundConfirmedAt).map(confirmedAt -> true).orElse(false);
    }

    @Transactional(readOnly = true)
    public RefundRequest getRefundRequest(long transactionId) {
        PaymentTransaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
        if (transaction.getStatus() != PaymentStatus.REFUND_PENDING) return null;
        ProgramPurchase purchase = purchaseRepository.findByPaymentTransaction_Id(transactionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Purchase is not linked to payment"));
        return new RefundRequest(purchase.getUser().getId(), purchase.getProgram().getId(),
                transaction.getUser().getTelegramUserId(), transaction.getTelegramChargeId(), transactionId);
    }

    @Transactional
    public void completeByTransactionId(long transactionId) {
        RefundRequest request = getRefundRequest(transactionId);
        if (request != null) complete(request);
    }

    @Transactional
    public void cancelByTransactionId(long transactionId) {
        transactionRepository.findByIdForUpdate(transactionId)
                .filter(transaction -> transaction.getStatus() == PaymentStatus.REFUND_PENDING
                        && transaction.getRefundConfirmedAt() == null)
                .ifPresent(PaymentTransaction::cancelRefund);
    }

    public record RefundRequest(long userId, long programId, long telegramUserId, String chargeId,
                                long transactionId) {
    }
}
