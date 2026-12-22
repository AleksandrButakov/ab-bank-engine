package ru.anbn.credit.scoring.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record LoanApplicationRequest(
        @NotNull Long userId,
        @NotBlank String passport,
        @NotNull @DecimalMin("1.0") BigDecimal monthlyIncome,
        @NotNull @DecimalMin("1000.0") BigDecimal requestedAmount,
        @NotNull @Min(1) Integer termMonths) {
}
