package com.fitness.platform.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    Optional<PaymentTransaction> findByInvoicePayload(String invoicePayload);
    Optional<PaymentTransaction> findByTelegramChargeId(String telegramChargeId);
    boolean existsByUser_IdAndProgram_IdAndStatus(long userId, long programId, PaymentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select payment from PaymentTransaction payment where payment.user.id = :userId " +
            "and payment.program.id = :programId and payment.status = :status")
    Optional<PaymentTransaction> findForUpdateByUserAndProgramAndStatus(
            @Param("userId") long userId,
            @Param("programId") long programId,
            @Param("status") PaymentStatus status
    );

    @Modifying
    @Query("update PaymentTransaction payment set payment.status = :failed, payment.updatedAt = :now " +
            "where payment.status = :pending and payment.expiresAt <= :now")
    int failExpiredPending(@Param("pending") PaymentStatus pending,
                           @Param("failed") PaymentStatus failed,
                           @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select payment from PaymentTransaction payment where payment.invoicePayload = :payload")
    Optional<PaymentTransaction> findByInvoicePayloadForUpdate(@Param("payload") String payload);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select payment from PaymentTransaction payment where payment.id = :id")
    Optional<PaymentTransaction> findByIdForUpdate(@Param("id") long id);

    @Query("select payment.id from PaymentTransaction payment where payment.status = :status " +
            "and payment.updatedAt < :before order by payment.updatedAt")
    java.util.List<Long> findRefundPendingIdsBefore(@Param("status") PaymentStatus status,
                                                    @Param("before") Instant before,
                                                    Pageable pageable);
}
