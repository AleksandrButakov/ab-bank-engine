package ru.anbn.credit.loans.api.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import ru.anbn.credit.loans.domain.service.LoanService;
import ru.anbn.credit.loans.infrastructure.persistence.repository.LoanRepository;

import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
public class LoanProcessingController {

    public record LoanSummaryDto(
            Long id,
            Long userId,
            java.math.BigDecimal principalAmount,
            java.math.BigDecimal accruedInterest,
            String status) {
    }

    private final LoanService loanService;
    private final LoanRepository loanRepository;

    @PostMapping("/close-day")
    public Map<String, Object> runEndOfDayBatch() {
        long start = System.currentTimeMillis();
        int processed = loanService.accrueDailyInterestBatch();
        long durationMs = System.currentTimeMillis() - start;
        return Map.of(
                "status", "COMPLETED",
                "processedLoans", processed,
                "executionTimeMs", durationMs);
    }

    @GetMapping
    public List<LoanSummaryDto> getAllLoans() {
        return loanRepository.findAll().stream()
                .map(l -> new LoanSummaryDto(
                        l.getId(), l.getUserId(), l.getPrincipalAmount(), l.getAccruedInterest(), l.getStatus()))
                .toList();
    }
}
