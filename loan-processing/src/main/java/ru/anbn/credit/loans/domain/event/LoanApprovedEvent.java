package ru.anbn.credit.loans.domain.event;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record LoanApprovedEvent(
        UUID applicationId,
        Long userId,
        BigDecimal approvedAmount,
        BigDecimal interestRate,
        Integer termMonths,
        OffsetDateTime approvedAt) {
}
