package ru.anbn.credit.scoring.api.dto;

import java.util.UUID;

public record ScoringResponse(UUID applicationId, String status, String reason) {
}
