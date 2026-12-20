package com.fitness.platform.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    Optional<PaymentTransaction> findByInvoicePayload(String invoicePayload);
    Optional<PaymentTransaction> findByTelegramChargeId(String telegramChargeId);
    boolean existsByUser_IdAndProgram_IdAndStatus(long userId, long programId, PaymentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select payment from PaymentTransaction payment where payment.invoicePayload = :payload")
    Optional<PaymentTransaction> findByInvoicePayloadForUpdate(@Param("payload") String payload);
}
