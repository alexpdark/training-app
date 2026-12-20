package com.fitness.platform.payment;

import com.fitness.platform.program.AccessType;
import com.fitness.platform.program.ProgramPurchase;
import com.fitness.platform.program.ProgramPurchaseRepository;
import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {
    private static final Logger logger = LoggerFactory.getLogger(PaymentService.class);
    private static final int REFUND_COMPLETION_ATTEMPTS = 3;
    private static final long REFUND_RETRY_DELAY_MILLIS = 100;
    private final PaymentTransactionRepository transactionRepository;
    private final ProgramPurchaseRepository purchaseRepository;
    private final TelegramBotClient telegramBotClient;
    private final PurchaseRefundService refundService;
    private final PaymentInvoiceService invoiceService;

    public PaymentService(PaymentTransactionRepository transactionRepository,
                          ProgramPurchaseRepository purchaseRepository,
                          TelegramBotClient telegramBotClient,
                          PurchaseRefundService refundService,
                          PaymentInvoiceService invoiceService) {
        this.transactionRepository = transactionRepository;
        this.purchaseRepository = purchaseRepository;
        this.telegramBotClient = telegramBotClient;
        this.refundService = refundService;
        this.invoiceService = invoiceService;
    }

    public InvoiceResponse createInvoice(long userId, long programId) {
        PendingInvoice invoice = invoiceService.createPendingInvoice(userId, programId);
        try {
            String invoiceLink = telegramBotClient.createInvoiceLink(
                    invoice.title(), invoice.description(), invoice.payload(), invoice.amountStars()
            );
            return new InvoiceResponse(invoice.payload(), invoice.amountStars(), "XTR", invoiceLink);
        } catch (RuntimeException exception) {
            invoiceService.markInvoiceFailed(invoice.payload());
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public PreCheckoutResult validatePreCheckout(String payload, long telegramUserId, String currency, int amount) {
        Optional<PaymentTransaction> optional = transactionRepository.findByInvoicePayload(payload);
        if (optional.isEmpty()) return PreCheckoutResult.deny("This invoice is invalid or expired.");
        PaymentTransaction transaction = optional.get();
        if (transaction.getStatus() != PaymentStatus.PENDING
                || transaction.isExpiredAt(Instant.now())
                || transaction.getUser().getTelegramUserId().longValue() != telegramUserId
                || !"XTR".equals(currency)
                || transaction.getAmountStars() != amount
                || transaction.getProgram().getAccessType() != AccessType.PAID
                || !transaction.getProgram().isPublished()) {
            return PreCheckoutResult.deny("Payment details could not be verified.");
        }
        return PreCheckoutResult.allow();
    }

    @Transactional
    public void processSuccessfulPayment(String payload, long telegramUserId, String currency,
                                         int amount, String chargeId) {
        PaymentTransaction transaction = transactionRepository.findByInvoicePayloadForUpdate(payload)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment invoice not found"));
        if (transaction.getUser().getTelegramUserId().longValue() != telegramUserId
                || !"XTR".equals(currency)
                || !transaction.getCurrency().equals(currency)
                || transaction.getAmountStars() != amount
                || chargeId == null || chargeId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Payment details do not match the invoice");
        }
        if (transaction.getStatus() == PaymentStatus.SUCCEEDED
                && chargeId.equals(transaction.getTelegramChargeId())) {
            return;
        }
        if ((transaction.getStatus() == PaymentStatus.REFUND_PENDING
                || transaction.getStatus() == PaymentStatus.REFUNDED)
                && chargeId.equals(transaction.getTelegramChargeId())) {
            return;
        }
        if (transaction.getStatus() != PaymentStatus.PENDING && transaction.getStatus() != PaymentStatus.FAILED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment is not pending");
        }
        Optional<PaymentTransaction> previousCharge = transactionRepository.findByTelegramChargeId(chargeId);
        if (previousCharge.isPresent() && !previousCharge.get().getId().equals(transaction.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment charge has already been processed");
        }

        if (transaction.getStatus() == PaymentStatus.FAILED || transaction.isExpiredAt(Instant.now())) {
            logger.warn("Telegram confirmed payment for failed or expired invoice transaction {}", transaction.getId());
        }
        transaction.succeed(chargeId);
        long userId = transaction.getUser().getId();
        long programId = transaction.getProgram().getId();
        if (purchaseRepository.findByUser_IdAndProgram_IdAndRevokedAtIsNull(userId, programId).isEmpty()) {
            purchaseRepository.saveAndFlush(new ProgramPurchase(
                    transaction.getUser(), transaction.getProgram(), transaction
            ));
        }
    }

    public void refundPurchase(long userId, long programId) {
        PurchaseRefundService.RefundRequest refund = refundService.begin(userId, programId);
        try {
            telegramBotClient.refundStarPayment(refund.telegramUserId(), refund.chargeId());
        } catch (RuntimeException exception) {
            throw exception;
        }
        refundService.markTelegramRefundConfirmed(refund);
        completeRefundWithRetry(refund);
    }

    public void reconcileRefund(long transactionId) {
        PurchaseRefundService.RefundRequest refund = refundService.getRefundRequest(transactionId);
        if (refund == null) return;
        if (!refundService.isTelegramRefundConfirmed(transactionId)) {
            telegramBotClient.refundStarPayment(refund.telegramUserId(), refund.chargeId());
            refundService.markTelegramRefundConfirmed(refund);
        }
        completeRefundWithRetry(refund);
    }

    private void completeRefundWithRetry(PurchaseRefundService.RefundRequest refund) {
        for (int attempt = 1; attempt <= REFUND_COMPLETION_ATTEMPTS; attempt++) {
            try {
                refundService.complete(refund);
                return;
            } catch (RuntimeException completionFailure) {
                if (attempt == REFUND_COMPLETION_ATTEMPTS) throw completionFailure;
                try {
                    Thread.sleep(REFUND_RETRY_DELAY_MILLIS);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted while retrying refund completion", interrupted);
                }
            }
        }
    }

    @Transactional(readOnly = true)
    public List<PurchaseResponse> getPurchases(long userId) {
        return purchaseRepository.findAllByUser_IdAndRevokedAtIsNullOrderByPurchasedAtDesc(userId).stream()
                .map(purchase -> new PurchaseResponse(
                        purchase.getProgram().getId(), purchase.getProgram().getTitle(),
                        purchase.getProgram().getCoverUrl(), purchase.getPurchasedAt()
                ))
                .toList();
    }

    public record InvoiceResponse(String invoicePayload, int amountStars, String currency, String invoiceLink) {
    }

    record PendingInvoice(String title, String description, String payload, int amountStars) {
    }

    public record PreCheckoutResult(boolean approved, String errorMessage) {
        static PreCheckoutResult allow() { return new PreCheckoutResult(true, null); }
        static PreCheckoutResult deny(String reason) { return new PreCheckoutResult(false, reason); }
    }

    public record PurchaseResponse(long programId, String title, String coverUrl, Instant purchasedAt) {
    }
}
