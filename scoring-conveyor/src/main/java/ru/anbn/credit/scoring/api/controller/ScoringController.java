package ru.anbn.credit.scoring.api.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import ru.anbn.credit.scoring.api.dto.LoanApplicationRequest;
import ru.anbn.credit.scoring.api.dto.ScoringResponse;
import ru.anbn.credit.scoring.domain.service.ScoringService;

@RestController
@RequestMapping("/api/v1/scoring")
@RequiredArgsConstructor
public class ScoringController {

    private final ScoringService scoringService;

    @PostMapping("/evaluate")
    public Mono<ScoringResponse> evaluate(@Valid @RequestBody LoanApplicationRequest request) {
        return scoringService.evaluateApplication(request);
    }
}
