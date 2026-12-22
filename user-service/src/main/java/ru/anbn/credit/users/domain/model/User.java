package ru.anbn.credit.users.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {
    private Long id;
    private String firstName;
    private String lastName;
    private String passport;
    private BigDecimal monthlyIncome;
    private BigDecimal accountBalance;
    private OffsetDateTime createdAt;
    private Long version;
}
