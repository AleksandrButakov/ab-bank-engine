package ru.anbn.credit.loans.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import ru.anbn.credit.loans.domain.event.LoanApprovedEvent;
import ru.anbn.credit.loans.infrastructure.persistence.entity.LoanEntity;
import ru.anbn.credit.loans.infrastructure.persistence.repository.LoanRepository;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    private LoanService loanService;

    @BeforeEach
    void setUp() {
        loanService = new LoanService(loanRepository, kafkaTemplate, Executors.newFixedThreadPool(2));
    }

    @Test
    void shouldOpenLoanWithScheduleAndPublishKafkaEvent() {
        UUID appId = UUID.randomUUID();
        var event = new LoanApprovedEvent(
                appId, 1L, new BigDecimal("120000.00"), new BigDecimal("18.50"), 12, OffsetDateTime.now());

        when(loanRepository.existsByApplicationId(appId)).thenReturn(false);
        when(loanRepository.save(any(LoanEntity.class))).thenAnswer(invocation -> {
            LoanEntity entity = invocation.getArgument(0);
            entity.setId(100L);
            return entity;
        });

        loanService.openLoan(event);

        ArgumentCaptor<LoanEntity> loanCaptor = ArgumentCaptor.forClass(LoanEntity.class);
        verify(loanRepository).save(loanCaptor.capture());

        LoanEntity saved = loanCaptor.getValue();
        assertThat(saved.getStatus()).isEqualTo("ACTIVE");
        assertThat(saved.getSchedules()).hasSize(12);
        verify(kafkaTemplate).send(eq("loan-activated"), eq("100"), any());
    }

    @Test
    void shouldIgnoreDuplicateApplicationEvent() {
        UUID appId = UUID.randomUUID();
        var event = new LoanApprovedEvent(
                appId, 1L, new BigDecimal("120000.00"), new BigDecimal("18.50"), 12, OffsetDateTime.now());

        when(loanRepository.existsByApplicationId(appId)).thenReturn(true);

        loanService.openLoan(event);

        verify(loanRepository, never()).save(any());
        verify(kafkaTemplate, never()).send(any(), any(), any());
    }

    @Test
    void shouldAccrueDailyInterestInBatch() {
        LoanEntity activeLoan = LoanEntity.builder()
                .id(1L)
                .principalAmount(new BigDecimal("365000.00"))
                .interestRate(new BigDecimal("10.00"))
                .accruedInterest(BigDecimal.ZERO)
                .status("ACTIVE")
                .build();

        when(loanRepository.findAllByStatus("ACTIVE")).thenReturn(List.of(activeLoan));

        int processed = loanService.accrueDailyInterestBatch();

        assertThat(processed).isEqualTo(1);
        // (365 000 * 10%) / 365 дней = ровно 100.00 в день
        assertThat(activeLoan.getAccruedInterest()).isEqualByComparingTo(new BigDecimal("100.00"));
        verify(loanRepository).saveAll(any());
    }

    @Test
    void shouldAccrueDailyInterestInBatchForThousandsOfLoans() {
        int totalLoans = 2000;
        java.util.List<LoanEntity> activeLoans = java.util.stream.IntStream.rangeClosed(1, totalLoans)
                .mapToObj(i -> LoanEntity.builder()
                        .id((long) i)
                        .principalAmount(new BigDecimal("365000.00"))
                        .interestRate(new BigDecimal("10.00"))
                        .accruedInterest(BigDecimal.ZERO)
                        .status("ACTIVE")
                        .build())
                .toList();

        when(loanRepository.findAllByStatus("ACTIVE")).thenReturn(activeLoans);

        int processed = loanService.accrueDailyInterestBatch();

        assertThat(processed).isEqualTo(totalLoans);
        // Проверяем выборочно первый, 501-й (второй батч) и последний (четвертый батч) кредиты:
        // (365 000 * 10%) / 365 дней = ровно 100.00 в день
        assertThat(activeLoans.getFirst().getAccruedInterest()).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(activeLoans.get(500).getAccruedInterest()).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(activeLoans.getLast().getAccruedInterest()).isEqualByComparingTo(new BigDecimal("100.00"));

        // Убеждаемся, что saveAll вызвался ровно 4 раза (по числу пачек 2000 / 500)
        verify(loanRepository, org.mockito.Mockito.times(4)).saveAll(any());
    }
}
