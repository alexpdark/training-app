package com.fitness.platform.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class RefundReconciliationJob {
    private static final Logger logger = LoggerFactory.getLogger(RefundReconciliationJob.class);
    private final PaymentTransactionRepository transactionRepository;
    private final PurchaseRefundService refundService;
    private final Duration reconciliationAge;

    public RefundReconciliationJob(PaymentTransactionRepository transactionRepository,
                                  PurchaseRefundService refundService,
                                  @org.springframework.beans.factory.annotation.Value(
                                          "${app.payment.refund-reconcile-after:PT10M}") Duration reconciliationAge) {
        this.transactionRepository = transactionRepository;
        this.refundService = refundService;
        this.reconciliationAge = reconciliationAge;
    }

    @Scheduled(fixedDelay = 300_000)
    public void reconcileRefunds() {
        var transactionIds = transactionRepository.findRefundPendingIdsBefore(
                PaymentStatus.REFUND_PENDING, Instant.now().minus(reconciliationAge), PageRequest.of(0, 100)
        );
        for (Long transactionId : transactionIds) {
            try {
                refundService.completeByTransactionId(transactionId);
                logger.info("Reconciled pending refund for transaction {}", transactionId);
            } catch (RuntimeException completionFailure) {
                try {
                    refundService.cancelByTransactionId(transactionId);
                    logger.error("Could not complete refund; restored payment state for transaction {}",
                            transactionId, completionFailure);
                } catch (RuntimeException rollbackFailure) {
                    logger.error("Could not reconcile or roll back refund transaction {}", transactionId,
                            rollbackFailure);
                }
            }
        }
    }
}