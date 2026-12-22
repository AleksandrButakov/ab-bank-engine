package ru.anbn.credit.scoring.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import reactor.test.StepVerifier;
import ru.anbn.credit.scoring.api.dto.LoanApplicationRequest;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScoringServiceTest {

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private ScoringService scoringService;

    @Test
    void shouldApproveLoanWhenAllChecksPass() {
        when(kafkaTemplate.send(eq("scoring-approved"), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));

        var request =
                new LoanApplicationRequest(1L, "4500 123456", new BigDecimal("150000"), new BigDecimal("300000"), 12);

        StepVerifier.create(scoringService.evaluateApplication(request))
                .assertNext(response -> {
                    assertThat(response.status()).isEqualTo("APPROVED");
                    assertThat(response.applicationId()).isNotNull();
                })
                .verifyComplete();

        verify(kafkaTemplate).send(eq("scoring-approved"), any(), any());
    }

    @Test
    void shouldRejectLoanWhenDebtLoadIsTooHigh() {
        var request =
                new LoanApplicationRequest(1L, "4500 123456", new BigDecimal("60000"), new BigDecimal("600000"), 12);

        StepVerifier.create(scoringService.evaluateApplication(request))
                .assertNext(response -> assertThat(response.status()).isEqualTo("REJECTED"))
                .verifyComplete();

        verify(kafkaTemplate, never()).send(any(), any(), any());
    }
}
