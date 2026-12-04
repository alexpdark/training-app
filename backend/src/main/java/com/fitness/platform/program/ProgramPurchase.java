package com.fitness.platform.program;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Column;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import com.fitness.platform.user.User;
import com.fitness.platform.payment.PaymentTransaction;
import java.time.Instant;

@Entity
@Table(name = "program_purchases")
public class ProgramPurchase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id", nullable = false)
    private WorkoutProgram program;

    @Column(name = "purchased_at", nullable = false, updatable = false)
    private Instant purchasedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_transaction_id", unique = true)
    private PaymentTransaction paymentTransaction;

    protected ProgramPurchase() {
    }

    public ProgramPurchase(User user, WorkoutProgram program, PaymentTransaction paymentTransaction) {
        this.user = user;
        this.program = program;
        this.paymentTransaction = paymentTransaction;
    }

    public void revoke(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public WorkoutProgram getProgram() { return program; }
    public Instant getPurchasedAt() { return purchasedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public PaymentTransaction getPaymentTransaction() { return paymentTransaction; }
}
