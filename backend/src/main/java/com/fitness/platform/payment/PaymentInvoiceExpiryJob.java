package com.fitness.platform.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class PaymentInvoiceExpiryJob {
    private static final Logger logger = LoggerFactory.getLogger(PaymentInvoiceExpiryJob.class);
    private final PaymentTransactionRepository transactionRepository;

    public PaymentInvoiceExpiryJob(PaymentTransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Scheduled(fixedDelay = 600_000)
    @Transactional
    public void expirePendingInvoices() {
        int expired = transactionRepository.failExpiredPending(PaymentStatus.PENDING, PaymentStatus.FAILED, Instant.now());
        if (expired > 0) logger.info("Marked {} expired payment invoices as failed", expired);
    }
}