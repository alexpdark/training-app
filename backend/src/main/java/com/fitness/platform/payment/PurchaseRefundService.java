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
    private final int refundMaxCompletedWorkouts;

    public PurchaseRefundService(ProgramPurchaseRepository purchaseRepository,
                                 PaymentTransactionRepository transactionRepository,
                                 WorkoutRepository workoutRepository,
                                 @Value("${app.payment.refund-window:PT48H}") Duration refundWindow,
                                 @Value("${app.payment.refund-max-completed-workouts:1}") int refundMaxCompletedWorkouts) {
        this.purchaseRepository = purchaseRepository;
        this.transactionRepository = transactionRepository;
        this.workoutRepository = workoutRepository;
        this.refundWindow = refundWindow;
        this.refundMaxCompletedWorkouts = refundMaxCompletedWorkouts;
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
        if (purchase.getPurchasedAt().plus(refundWindow).isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The refund window has expired");
        }
        if (workoutRepository.countCompletedByUserAndProgram(userId, programId) > refundMaxCompletedWorkouts) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Refund is unavailable after completing more than " + refundMaxCompletedWorkouts + " workouts");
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
        completeByTransactionId(request.transactionId());
    }

    @Transactional
    public void completeByTransactionId(long transactionId) {
        PaymentTransaction transaction = transactionRepository.findByIdForUpdate(transactionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
        if (transaction.getStatus() == PaymentStatus.REFUNDED) return;
        if (transaction.getStatus() != PaymentStatus.REFUND_PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refund is not pending");
        }
        transaction.refund();
        purchaseRepository.findByPaymentTransaction_Id(transactionId)
                .filter(purchase -> purchase.getRevokedAt() == null)
                .ifPresent(purchase -> purchase.revoke(Instant.now()));
    }

    @Transactional
    public void cancel(RefundRequest request) {
        cancelByTransactionId(request.transactionId());
    }

    @Transactional
    public void cancelByTransactionId(long transactionId) {
        transactionRepository.findByIdForUpdate(transactionId)
                .filter(transaction -> transaction.getStatus() == PaymentStatus.REFUND_PENDING)
                .ifPresent(PaymentTransaction::cancelRefund);
    }

    public record RefundRequest(long userId, long programId, long telegramUserId, String chargeId,
                                long transactionId) {
    }
}
