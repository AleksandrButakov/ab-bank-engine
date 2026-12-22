package ru.anbn.credit.loans.api.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.anbn.credit.loans.domain.event.LoanApprovedEvent;
import ru.anbn.credit.loans.domain.service.LoanService;

@Slf4j
@Component
@RequiredArgsConstructor
public class ScoringEventListener {

    private final LoanService loanService;

    @KafkaListener(topics = "scoring-approved", groupId = "loan-processing-group")
    public void handleLoanApproved(LoanApprovedEvent event) {
        log.info("Получено событие одобрения из Kafka: applicationId={}", event.applicationId());
        loanService.openLoan(event);
    }
}
