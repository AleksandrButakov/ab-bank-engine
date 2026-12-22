package ru.anbn.credit.scoring.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import ru.anbn.credit.scoring.api.dto.LoanApplicationRequest;
import ru.anbn.credit.scoring.api.dto.ScoringResponse;
import ru.anbn.credit.scoring.domain.event.LoanApprovedEvent;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScoringService {

    private static final String TOPIC_SCORING_APPROVED = "scoring-approved";
    private static final BigDecimal DEFAULT_INTEREST_RATE = new BigDecimal("18.50");

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public Mono<ScoringResponse> evaluateApplication(LoanApplicationRequest request) {
        UUID appId = UUID.randomUUID();
        log.info("Запуск реактивного скоринга заявки {} для userId={}", appId, request.userId());

        // Запускаем 3 проверки параллельно через Mono.zip
        return Mono.zip(checkCreditBureau(request.passport()), checkAntifraud(request.userId()), checkDebtLoad(request))
                .flatMap(tuple -> {
                    boolean bkiOk = tuple.getT1();
                    boolean antifraudOk = tuple.getT2();
                    boolean debtLoadOk = tuple.getT3();

                    if (!bkiOk || !antifraudOk) {
                        log.warn("Заявка {} отклонена по безопасности/БКИ", appId);
                        return Mono.just(new ScoringResponse(appId, "REJECTED", "Отказ службы безопасности или БКИ"));
                    }
                    if (!debtLoadOk) {
                        log.warn("Заявка {} отклонена по высокому ПДН", appId);
                        return Mono.just(
                                new ScoringResponse(appId, "REJECTED", "Превышен показатель долговой нагрузки"));
                    }

                    LoanApprovedEvent event = new LoanApprovedEvent(
                            appId,
                            request.userId(),
                            request.requestedAmount(),
                            DEFAULT_INTEREST_RATE,
                            request.termMonths(),
                            OffsetDateTime.now());

                    // Отправляем событие одобрения в Kafka
                    return Mono.fromFuture(kafkaTemplate.send(TOPIC_SCORING_APPROVED, appId.toString(), event))
                            .doOnSuccess(res -> log.info(
                                    "Заявка {} одобрена и отправлена в топик {}", appId, TOPIC_SCORING_APPROVED))
                            .thenReturn(
                                    new ScoringResponse(appId, "APPROVED", "Кредит одобрен и передан в процессинг"));
                });
    }

    // Имитация неблокирующего сетевого вызова в БКИ (задержка 300мс)
    private Mono<Boolean> checkCreditBureau(String passport) {
        return Mono.delay(Duration.ofMillis(300))
                .map(tick -> !passport.startsWith("0000")); // Паспорта на 0000 в черном списке
    }

    // Имитация неблокирующего сетевого вызова в Антифрод (задержка 200мс)
    private Mono<Boolean> checkAntifraud(Long userId) {
        return Mono.delay(Duration.ofMillis(200)).map(tick -> userId != null && userId > 0);
    }

    // Проверка платежеспособности: ежемесячный платеж не должен превышать 50% дохода
    private Mono<Boolean> checkDebtLoad(LoanApplicationRequest request) {
        return Mono.fromSupplier(() -> {
            BigDecimal monthlyPayment =
                    request.requestedAmount().divide(BigDecimal.valueOf(request.termMonths()), 2, RoundingMode.HALF_UP);
            BigDecimal maxAllowedPayment = request.monthlyIncome().multiply(new BigDecimal("0.50"));
            return monthlyPayment.compareTo(maxAllowedPayment) <= 0;
        });
    }
}
