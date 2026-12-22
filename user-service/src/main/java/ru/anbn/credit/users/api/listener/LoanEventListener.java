package ru.anbn.credit.users.api.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.anbn.credit.users.domain.event.LoanActivatedEvent;
import ru.anbn.credit.users.domain.service.UserService;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoanEventListener {

    private final UserService userService;

    @KafkaListener(topics = "loan-activated", groupId = "user-service-group")
    public void handleLoanActivated(LoanActivatedEvent event) {
        log.info(
                "Получено событие активации кредита loanId={} для userId={}, сумма={}",
                event.loanId(),
                event.userId(),
                event.amount());
        userService.depositToAccount(event.userId(), event.amount());
    }
}
