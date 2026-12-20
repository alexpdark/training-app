package com.fitness.platform.program;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProgramPurchaseRepository extends JpaRepository<ProgramPurchase, Long> {
    boolean existsByUser_IdAndProgram_IdAndRevokedAtIsNull(long userId, long programId);
    java.util.List<ProgramPurchase> findAllByUser_IdAndRevokedAtIsNullOrderByPurchasedAtDesc(long userId);
    java.util.Optional<ProgramPurchase> findByUser_IdAndProgram_IdAndRevokedAtIsNull(long userId, long programId);
    java.util.Optional<ProgramPurchase> findByPaymentTransaction_Id(long transactionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select purchase from ProgramPurchase purchase " +
            "where purchase.user.id = :userId and purchase.program.id = :programId and purchase.revokedAt is null")
    java.util.Optional<ProgramPurchase> findActivePurchaseForUpdate(
            @Param("userId") long userId,
            @Param("programId") long programId
    );
}
