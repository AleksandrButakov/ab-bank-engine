package ru.anbn.credit.loans.domain.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.anbn.credit.loans.domain.event.LoanActivatedEvent;
import ru.anbn.credit.loans.domain.event.LoanApprovedEvent;
import ru.anbn.credit.loans.infrastructure.persistence.entity.LoanEntity;
import ru.anbn.credit.loans.infrastructure.persistence.entity.PaymentScheduleEntity;
import ru.anbn.credit.loans.infrastructure.persistence.repository.LoanRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

@Slf4j
@Service
public class LoanService {

    private static final String TOPIC_LOAN_ACTIVATED = "loan-activated";
    private static final BigDecimal DAYS_IN_YEAR = new BigDecimal("365");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final LoanRepository loanRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ExecutorService batchExecutor;

    public LoanService(
            LoanRepository loanRepository,
            KafkaTemplate<String, Object> kafkaTemplate,
            @Qualifier("interestBatchExecutor") ExecutorService batchExecutor) {
        this.loanRepository = loanRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.batchExecutor = batchExecutor;
    }

    @Transactional
    public void openLoan(LoanApprovedEvent event) {
        // Идемпотентность: защита от повторной обработки одного и того же сообщения из Kafka
        if (loanRepository.existsByApplicationId(event.applicationId())) {
            log.warn("Заявка {} уже обработана, пропускаем дубль", event.applicationId());
            return;
        }

        LoanEntity loan = LoanEntity.builder()
                .applicationId(event.applicationId())
                .userId(event.userId())
                .principalAmount(event.approvedAmount())
                .accruedInterest(BigDecimal.ZERO)
                .interestRate(event.interestRate())
                .termMonths(event.termMonths())
                .status("ACTIVE")
                .build();

        // Генерируем график платежей
        BigDecimal monthlyPrincipal =
                event.approvedAmount().divide(BigDecimal.valueOf(event.termMonths()), 2, RoundingMode.HALF_UP);
        BigDecimal monthlyInterest = event.approvedAmount()
                .multiply(event.interestRate())
                .divide(HUNDRED, 2, RoundingMode.HALF_UP)
                .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);

        for (int i = 1; i <= event.termMonths(); i++) {
            PaymentScheduleEntity item = PaymentScheduleEntity.builder()
                    .loan(loan)
                    .paymentNumber(i)
                    .paymentDate(LocalDate.now().plusMonths(i))
                    .principalPart(monthlyPrincipal)
                    .interestPart(monthlyInterest)
                    .isPaid(false)
                    .build();
            loan.getSchedules().add(item);
        }

        LoanEntity savedLoan = loanRepository.save(loan);
        log.info("Открыт кредитный договор id={} для userId={}", savedLoan.getId(), savedLoan.getUserId());

        // Публикуем событие для зачисления денег на счет клиента в user-service
        LoanActivatedEvent activatedEvent =
                new LoanActivatedEvent(savedLoan.getId(), savedLoan.getUserId(), savedLoan.getPrincipalAmount());
        kafkaTemplate.send(TOPIC_LOAN_ACTIVATED, savedLoan.getId().toString(), activatedEvent);
    }

    // Многопоточный Batch-процесс начисления дневных процентов
    public int accrueDailyInterestBatch() {
        List<LoanEntity> activeLoans = loanRepository.findAllByStatus("ACTIVE");
        if (activeLoans.isEmpty()) {
            return 0;
        }

        log.info("Запуск многопоточного начисления процентов для {} активных договоров", activeLoans.size());
        int batchSize = 500;
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (int i = 0; i < activeLoans.size(); i += batchSize) {
            List<LoanEntity> batch = activeLoans.subList(i, Math.min(i + batchSize, activeLoans.size()));
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> processBatch(batch), batchExecutor);
            futures.add(future);
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        log.info("Начисление процентов успешно завершено");
        return activeLoans.size();
    }

    @Transactional
    protected void processBatch(List<LoanEntity> batch) {
        log.debug(
                "Поток {} обрабатывает пачку из {} кредитов",
                Thread.currentThread().getName(),
                batch.size());
        for (LoanEntity loan : batch) {
            // Дневной процент = (Тело * Ставка / 100) / 365
            BigDecimal dailyInterest = loan.getPrincipalAmount()
                    .multiply(loan.getInterestRate())
                    .divide(HUNDRED, 6, RoundingMode.HALF_UP)
                    .divide(DAYS_IN_YEAR, 2, RoundingMode.HALF_UP);
            loan.setAccruedInterest(loan.getAccruedInterest().add(dailyInterest));
        }
        loanRepository.saveAll(batch);
    }
}
