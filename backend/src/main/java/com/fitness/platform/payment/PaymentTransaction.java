package com.fitness.platform.payment;

import com.fitness.platform.program.WorkoutProgram;
import com.fitness.platform.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "payment_transactions")
public class PaymentTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id", nullable = false)
    private WorkoutProgram program;

    @Column(name = "invoice_payload", nullable = false, unique = true, length = 128)
    private String invoicePayload;

    @Column(name = "telegram_charge_id", unique = true, length = 128)
    private String telegramChargeId;

    @Column(name = "amount_stars", nullable = false)
    private int amountStars;

    @Column(nullable = false, length = 3)
    private String currency = "XTR";

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "payment_status")
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "refund_confirmed_at")
    private Instant refundConfirmedAt;

    protected PaymentTransaction() {
    }

    public PaymentTransaction(User user, WorkoutProgram program, String invoicePayload) {
        this(user, program, invoicePayload, null);
    }

    public PaymentTransaction(User user, WorkoutProgram program, String invoicePayload, Instant expiresAt) {
        this.user = user;
        this.program = program;
        this.invoicePayload = invoicePayload;
        this.amountStars = program.getPriceStars();
        this.expiresAt = expiresAt;
    }

    public void succeed(String chargeId) {
        this.telegramChargeId = chargeId;
        this.status = PaymentStatus.SUCCEEDED;
    }

    public void fail() {
        if (status == PaymentStatus.PENDING) this.status = PaymentStatus.FAILED;
    }

    public void refund() {
        this.status = PaymentStatus.REFUNDED;
    }

    public boolean isExpiredAt(Instant instant) {
        return expiresAt == null || !expiresAt.isAfter(instant);
    }

    public void beginRefund() {
        this.status = PaymentStatus.REFUND_PENDING;
    }

    public void markRefundConfirmed(Instant confirmedAt) {
        if (this.status == PaymentStatus.REFUND_PENDING && this.refundConfirmedAt == null) {
            this.refundConfirmedAt = confirmedAt;
        }
    }

    public void cancelRefund() {
        if (this.status == PaymentStatus.REFUND_PENDING) this.status = PaymentStatus.SUCCEEDED;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public WorkoutProgram getProgram() { return program; }
    public String getInvoicePayload() { return invoicePayload; }
    public String getTelegramChargeId() { return telegramChargeId; }
    public int getAmountStars() { return amountStars; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRefundConfirmedAt() { return refundConfirmedAt; }
}
