package com.fitness.platform.payment;

import com.fitness.platform.program.AccessType;
import com.fitness.platform.program.ProgramPurchase;
import com.fitness.platform.program.ProgramPurchaseRepository;
import com.fitness.platform.config.ApiRateLimiter;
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
    private final PaymentTransactionRepository transactionRepository;
    private final ProgramPurchaseRepository purchaseRepository;
    private final TelegramBotClient telegramBotClient;
    private final PurchaseRefundService refundService;
    private final PaymentInvoiceService invoiceService;
    private final ApiRateLimiter rateLimiter;

    public PaymentService(PaymentTransactionRepository transactionRepository,
                          ProgramPurchaseRepository purchaseRepository,
                          TelegramBotClient telegramBotClient,
                          PurchaseRefundService refundService,
                          PaymentInvoiceService invoiceService,
                          ApiRateLimiter rateLimiter) {
        this.transactionRepository = transactionRepository;
        this.purchaseRepository = purchaseRepository;
        this.telegramBotClient = telegramBotClient;
        this.refundService = refundService;
        this.invoiceService = invoiceService;
        this.rateLimiter = rateLimiter;
    }

    public InvoiceResponse createInvoice(long userId, long programId) {
        rateLimiter.checkPurchaseUser(userId);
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
                || transaction.getExpiresAt() == null || !transaction.getExpiresAt().isAfter(Instant.now())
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
        if (transaction.getStatus() != PaymentStatus.PENDING && transaction.getStatus() != PaymentStatus.FAILED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment is not pending");
        }
        if (transaction.getStatus() == PaymentStatus.FAILED
                || transaction.getExpiresAt() == null || !transaction.getExpiresAt().isAfter(Instant.now())) {
            logger.warn("Processing successful Telegram payment for expired or failed invoice transaction {}",
                    transaction.getId());
        }
        Optional<PaymentTransaction> previousCharge = transactionRepository.findByTelegramChargeId(chargeId);
        if (previousCharge.isPresent() && !previousCharge.get().getId().equals(transaction.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment charge has already been processed");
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
            refundService.cancel(refund);
            throw exception;
        }
        RuntimeException failure = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                refundService.complete(refund);
                return;
            } catch (RuntimeException exception) {
                failure = exception;
                if (attempt < 3) {
                    try {
                        Thread.sleep(100L * attempt);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("Refund completion was interrupted", interrupted);
                    }
                }
            }
        }
        logger.error("Telegram refund succeeded but local completion remains pending for transaction {}",
                refund.transactionId(), failure);
        throw failure;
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
