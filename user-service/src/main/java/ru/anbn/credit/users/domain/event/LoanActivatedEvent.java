package ru.anbn.credit.users.domain.event;

import java.math.BigDecimal;

public record LoanActivatedEvent(Long loanId, Long userId, BigDecimal amount) {
}
