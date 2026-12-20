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
    private final PaymentService paymentService;
    private final Duration reconciliationAge;

    public RefundReconciliationJob(PaymentTransactionRepository transactionRepository,
                                  PaymentService paymentService,
                                  @org.springframework.beans.factory.annotation.Value(
                                          "${app.payment.refund-reconcile-after:PT10M}") Duration reconciliationAge) {
        this.transactionRepository = transactionRepository;
        this.paymentService = paymentService;
        this.reconciliationAge = reconciliationAge;
    }

    @Scheduled(fixedDelay = 300_000)
    public void reconcileRefunds() {
        var transactionIds = transactionRepository.findRefundPendingIdsBefore(
                PaymentStatus.REFUND_PENDING, Instant.now().minus(reconciliationAge), PageRequest.of(0, 100)
        );
        for (Long transactionId : transactionIds) {
            try {
                paymentService.reconcileRefund(transactionId);
                logger.info("Reconciled pending refund for transaction {}", transactionId);
            } catch (RuntimeException completionFailure) {
                logger.error("Could not complete confirmed refund for transaction {}; it will be retried",
                        transactionId, completionFailure);
            }
        }
    }
}