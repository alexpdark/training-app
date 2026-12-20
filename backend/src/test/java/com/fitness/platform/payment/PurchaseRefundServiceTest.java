package com.fitness.platform.payment;

import com.fitness.platform.program.ProgramPurchase;
import com.fitness.platform.program.ProgramPurchaseRepository;
import com.fitness.platform.user.User;
import com.fitness.platform.workout.WorkoutRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurchaseRefundServiceTest {
    @Mock
    private ProgramPurchaseRepository purchaseRepository;
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private WorkoutRepository workoutRepository;
    @Mock
    private ProgramPurchase purchase;
    @Mock
    private PaymentTransaction transaction;
    @Mock
    private User user;

    private PurchaseRefundService refundService;

    @BeforeEach
    void setUp() {
        refundService = new PurchaseRefundService(purchaseRepository, transactionRepository,
                workoutRepository, Duration.ofHours(48), 1);
        lenient().when(purchaseRepository.findActivePurchaseForUpdate(3L, 9L)).thenReturn(Optional.of(purchase));
        lenient().when(purchase.getPaymentTransaction()).thenReturn(transaction);
        lenient().when(transaction.getStatus()).thenReturn(PaymentStatus.SUCCEEDED);
        lenient().when(transaction.getTelegramChargeId()).thenReturn("charge-9");
        lenient().when(transaction.getUser()).thenReturn(user);
        lenient().when(user.getTelegramUserId()).thenReturn(33L);
        lenient().when(transaction.getId()).thenReturn(12L);
        lenient().when(purchase.getPurchasedAt()).thenReturn(Instant.now().minus(Duration.ofHours(1)));
        lenient().when(workoutRepository.countCompletedByUserAndProgram(3L, 9L)).thenReturn(1L);
    }

    @Test
    void permitsRefundWithinWindowAtTheConfiguredWorkoutLimit() {
        PurchaseRefundService.RefundRequest request = refundService.begin(3L, 9L);

        assertEquals(12L, request.transactionId());
        verify(transaction).beginRefund();
        verify(transactionRepository).saveAndFlush(transaction);
    }

    @Test
    void rejectsRefundAfterTheConfiguredWindow() {
        when(purchase.getPurchasedAt()).thenReturn(Instant.now().minus(Duration.ofHours(49)));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> refundService.begin(3L, 9L));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(transaction, never()).beginRefund();
    }

    @Test
    void rejectsRefundAfterTooManyCompletedWorkouts() {
        when(workoutRepository.countCompletedByUserAndProgram(3L, 9L)).thenReturn(2L);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> refundService.begin(3L, 9L));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(transaction, never()).beginRefund();
    }

    @Test
    void completingRefundIsIdempotentAndRevokesPurchase() {
        when(transactionRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(transaction));
        when(transaction.getStatus()).thenReturn(PaymentStatus.REFUND_PENDING);
        when(purchaseRepository.findByPaymentTransaction_Id(12L)).thenReturn(Optional.of(purchase));
        when(purchase.getRevokedAt()).thenReturn(null);
        when(transaction.getRefundConfirmedAt()).thenReturn(Instant.now());
        PurchaseRefundService.RefundRequest request = new PurchaseRefundService.RefundRequest(
                3L, 9L, 33L, "charge-9", 12L
        );

        refundService.complete(request);
        when(transaction.getStatus()).thenReturn(PaymentStatus.REFUNDED);
        refundService.complete(request);

        verify(transaction).refund();
        verify(purchase).revoke(org.mockito.ArgumentMatchers.any(Instant.class));
    }
}