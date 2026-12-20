package com.fitness.platform.payment;

import com.fitness.platform.program.ProgramPurchaseRepository;
import com.fitness.platform.program.WorkoutProgram;
import com.fitness.platform.config.ApiRateLimiter;
import com.fitness.platform.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private ProgramPurchaseRepository purchaseRepository;
    @Mock
    private TelegramBotClient telegramBotClient;
    @Mock
    private PurchaseRefundService refundService;
    @Mock
    private PaymentInvoiceService invoiceService;
    @Mock
    private ApiRateLimiter rateLimiter;
    @Mock
    private User user;
    @Mock
    private WorkoutProgram program;

    @InjectMocks
    private PaymentService paymentService;

    @Test
    void preCheckoutRequiresMatchingStarsAmountAndUser() {
        PaymentTransaction transaction = pendingTransaction();
        when(user.getTelegramUserId()).thenReturn(42L);
        when(program.getAccessType()).thenReturn(com.fitness.platform.program.AccessType.PAID);
        when(program.isPublished()).thenReturn(true);
        when(transactionRepository.findByInvoicePayload("payload")).thenReturn(Optional.of(transaction));

        PaymentService.PreCheckoutResult valid = paymentService.validatePreCheckout("payload", 42, "XTR", 499);
        PaymentService.PreCheckoutResult invalidAmount = paymentService.validatePreCheckout("payload", 42, "XTR", 1);
        PaymentService.PreCheckoutResult invalidUser = paymentService.validatePreCheckout("payload", 43, "XTR", 499);

        assertEquals(true, valid.approved());
        assertEquals(false, invalidAmount.approved());
        assertEquals(false, invalidUser.approved());
    }

    @Test
    void successfulPaymentCreatesPurchaseOnceWhenWebhookIsRepeated() {
        PaymentTransaction transaction = pendingTransaction();
        when(user.getTelegramUserId()).thenReturn(42L);
        when(user.getId()).thenReturn(7L);
        when(program.getId()).thenReturn(9L);
        when(transactionRepository.findByInvoicePayloadForUpdate("payload")).thenReturn(Optional.of(transaction));
        when(purchaseRepository.findByUser_IdAndProgram_IdAndRevokedAtIsNull(7L, 9L))
                .thenReturn(Optional.empty());

        paymentService.processSuccessfulPayment("payload", 42, "XTR", 499, "charge-1");
        paymentService.processSuccessfulPayment("payload", 42, "XTR", 499, "charge-1");

        assertEquals(PaymentStatus.SUCCEEDED, transaction.getStatus());
        assertEquals("charge-1", transaction.getTelegramChargeId());
        verify(purchaseRepository, times(1)).saveAndFlush(any());
    }

    @Test
    void doesNotGrantAccessWhenSuccessfulPaymentDoesNotMatchInvoice() {
        PaymentTransaction transaction = pendingTransaction();
        when(user.getTelegramUserId()).thenReturn(42L);
        when(transactionRepository.findByInvoicePayloadForUpdate("payload")).thenReturn(Optional.of(transaction));

        org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> paymentService.processSuccessfulPayment("payload", 42, "XTR", 1, "charge-1")
        );

        assertEquals(PaymentStatus.PENDING, transaction.getStatus());
        verify(purchaseRepository, never()).saveAndFlush(any());
    }

    @Test
    void deniesPreCheckoutForExpiredInvoice() {
        PaymentTransaction transaction = new PaymentTransaction(user, program, "payload", Instant.now().minusSeconds(1));
        when(transactionRepository.findByInvoicePayload("payload")).thenReturn(Optional.of(transaction));

        PaymentService.PreCheckoutResult result = paymentService.validatePreCheckout("payload", 42, "XTR", 499);

        assertEquals(false, result.approved());
    }

    @Test
    void grantsAccessWhenTelegramConfirmsPaymentAfterInvoiceExpired() {
        PaymentTransaction transaction = pendingTransaction();
        transaction.fail();
        when(user.getTelegramUserId()).thenReturn(42L);
        when(user.getId()).thenReturn(7L);
        when(program.getId()).thenReturn(9L);
        when(transactionRepository.findByInvoicePayloadForUpdate("payload")).thenReturn(Optional.of(transaction));
        when(purchaseRepository.findByUser_IdAndProgram_IdAndRevokedAtIsNull(7L, 9L))
                .thenReturn(Optional.empty());

        paymentService.processSuccessfulPayment("payload", 42, "XTR", 499, "charge-late");

        assertEquals(PaymentStatus.SUCCEEDED, transaction.getStatus());
        verify(purchaseRepository).saveAndFlush(any());
    }

    @Test
    void retriesLocalRefundCompletionAfterTelegramRefundSucceeds() {
        PurchaseRefundService.RefundRequest refund = new PurchaseRefundService.RefundRequest(
                7L, 9L, 42L, "charge-1", 33L
        );
        when(refundService.begin(7L, 9L)).thenReturn(refund);
        org.mockito.Mockito.doThrow(new IllegalStateException("temporary failure"))
                .doThrow(new IllegalStateException("temporary failure"))
                .doNothing().when(refundService).complete(refund);

        paymentService.refundPurchase(7L, 9L);

        verify(refundService, times(3)).complete(refund);
        verify(telegramBotClient).refundStarPayment(42L, "charge-1");
    }

    private PaymentTransaction pendingTransaction() {
        when(program.getPriceStars()).thenReturn(499);
        return new PaymentTransaction(user, program, "payload", Instant.now().plus(Duration.ofHours(1)));
    }
}
