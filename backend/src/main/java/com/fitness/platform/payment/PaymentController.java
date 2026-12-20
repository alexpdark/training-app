package com.fitness.platform.payment;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "bearerAuth")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/programs/{programId}/purchase")
    public PaymentService.InvoiceResponse createInvoice(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long programId
    ) {
        return paymentService.createInvoice(userId(jwt), programId);
    }

    @GetMapping("/me/purchases")
    public List<PaymentService.PurchaseResponse> getPurchases(@AuthenticationPrincipal Jwt jwt) {
        return paymentService.getPurchases(userId(jwt));
    }

    @PostMapping("/purchases/{programId}/refund")
    public void refundPurchase(@AuthenticationPrincipal Jwt jwt, @PathVariable long programId) {
        paymentService.refundPurchase(userId(jwt), programId);
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }
}
