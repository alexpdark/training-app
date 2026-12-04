package com.fitness.platform.payment;

import com.fitness.platform.program.AccessType;
import com.fitness.platform.program.ProgramPurchaseRepository;
import com.fitness.platform.program.WorkoutProgram;
import com.fitness.platform.program.WorkoutProgramRepository;
import com.fitness.platform.user.User;
import com.fitness.platform.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.HexFormat;

@Service
public class PaymentInvoiceService {
    private final PaymentTransactionRepository transactionRepository;
    private final ProgramPurchaseRepository purchaseRepository;
    private final WorkoutProgramRepository programRepository;
    private final UserRepository userRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public PaymentInvoiceService(PaymentTransactionRepository transactionRepository,
                                 ProgramPurchaseRepository purchaseRepository,
                                 WorkoutProgramRepository programRepository,
                                 UserRepository userRepository) {
        this.transactionRepository = transactionRepository;
        this.purchaseRepository = purchaseRepository;
        this.programRepository = programRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public PaymentService.PendingInvoice createPendingInvoice(long userId, long programId) {
        WorkoutProgram program = programRepository.findByIdAndPublishedTrue(programId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Program not found"));
        if (program.getAccessType() != AccessType.PAID) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Free programs do not require a purchase");
        }
        if (purchaseRepository.existsByUser_IdAndProgram_IdAndRevokedAtIsNull(userId, programId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This program has already been purchased");
        }
        if (transactionRepository.existsByUser_IdAndProgram_IdAndStatus(userId, programId, PaymentStatus.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A purchase invoice is already pending");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        byte[] randomPayload = new byte[24];
        secureRandom.nextBytes(randomPayload);
        String payload = HexFormat.of().formatHex(randomPayload);
        transactionRepository.saveAndFlush(new PaymentTransaction(user, program, payload));
        return new PaymentService.PendingInvoice(program.getTitle(),
                program.getDescription(), payload, program.getPriceStars());
    }

    @Transactional
    public void markInvoiceFailed(String payload) {
        transactionRepository.findByInvoicePayloadForUpdate(payload)
                .ifPresent(PaymentTransaction::fail);
    }
}
