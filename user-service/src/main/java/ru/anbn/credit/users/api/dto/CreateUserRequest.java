package ru.anbn.credit.users.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateUserRequest(
        @NotBlank(message = "Имя обязательно") String firstName,
        @NotBlank(message = "Фамилия обязательна") String lastName,
        @NotBlank(message = "Паспорт обязателен") String passport,
        @NotNull(message = "Доход обязателен")
        @DecimalMin(value = "0.0", inclusive = false, message = "Доход должен быть больше 0")
        BigDecimal monthlyIncome) {
}
