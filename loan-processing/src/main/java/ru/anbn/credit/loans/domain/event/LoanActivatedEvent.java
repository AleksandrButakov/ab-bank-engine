package ru.anbn.credit.loans.domain.event;

import java.math.BigDecimal;

public record LoanActivatedEvent(Long loanId, Long userId, BigDecimal amount) {
}
