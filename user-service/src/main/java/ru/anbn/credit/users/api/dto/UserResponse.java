package ru.anbn.credit.users.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record UserResponse(
        Long id,
        String firstName,
        String lastName,
        String passport,
        BigDecimal monthlyIncome,
        BigDecimal accountBalance,
        OffsetDateTime createdAt) {
}
