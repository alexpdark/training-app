package com.fitness.platform.payment;

import com.fitness.platform.program.AccessType;
import com.fitness.platform.program.ProgramPurchaseRepository;
import com.fitness.platform.program.WorkoutProgram;
import com.fitness.platform.program.WorkoutProgramRepository;
import com.fitness.platform.user.User;
import com.fitness.platform.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentInvoiceServiceTest {
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private ProgramPurchaseRepository purchaseRepository;
    @Mock
    private WorkoutProgramRepository programRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private WorkoutProgram program;
    @Mock
    private User user;

    private PaymentInvoiceService paymentInvoiceService;

    @BeforeEach
    void setUp() {
        paymentInvoiceService = new PaymentInvoiceService(transactionRepository, purchaseRepository,
                programRepository, userRepository, Duration.ofMinutes(90));
        when(programRepository.findByIdAndPublishedTrue(9L)).thenReturn(Optional.of(program));
        when(program.getAccessType()).thenReturn(AccessType.PAID);
        when(program.getPriceStars()).thenReturn(499);
        when(program.getTitle()).thenReturn("Program");
        when(program.getDescription()).thenReturn("Description");
        when(purchaseRepository.existsByUser_IdAndProgram_IdAndRevokedAtIsNull(7L, 9L)).thenReturn(false);
        lenient().when(userRepository.findById(7L)).thenReturn(Optional.of(user));
    }

    @Test
    void reusesPayloadForAnUnexpiredPendingInvoice() {
        PaymentTransaction pending = new PaymentTransaction(user, program, "existing-payload",
                Instant.now().plus(Duration.ofMinutes(10)));
        when(transactionRepository.findForUpdateByUserAndProgramAndStatus(7L, 9L, PaymentStatus.PENDING))
                .thenReturn(Optional.of(pending));

        PaymentService.PendingInvoice invoice = paymentInvoiceService.createPendingInvoice(7L, 9L);

        assertEquals("existing-payload", invoice.payload());
        verify(transactionRepository, never()).saveAndFlush(any(PaymentTransaction.class));
    }

    @Test
    void expiresOldPendingInvoiceAndCreatesAnotherWithConfiguredTtl() {
        PaymentTransaction expired = new PaymentTransaction(user, program, "expired-payload",
                Instant.now().minusSeconds(1));
        when(transactionRepository.findForUpdateByUserAndProgramAndStatus(7L, 9L, PaymentStatus.PENDING))
                .thenReturn(Optional.of(expired));

        paymentInvoiceService.createPendingInvoice(7L, 9L);

        assertEquals(PaymentStatus.FAILED, expired.getStatus());
        ArgumentCaptor<PaymentTransaction> transactionCaptor = ArgumentCaptor.forClass(PaymentTransaction.class);
        verify(transactionRepository).saveAndFlush(transactionCaptor.capture());
        PaymentTransaction newTransaction = transactionCaptor.getValue();
        assertNotEquals("expired-payload", newTransaction.getInvoicePayload());
        assertTrue(newTransaction.getExpiresAt().isAfter(Instant.now().plus(Duration.ofMinutes(85))));
        verify(transactionRepository).flush();
    }
}