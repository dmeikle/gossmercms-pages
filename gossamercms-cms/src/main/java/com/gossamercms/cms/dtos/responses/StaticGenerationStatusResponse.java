package com.gossamercms.cms.dtos.responses;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class StaticGenerationStatusResponse {
    private StaticGenerationJobResponse latest;
    private UUID activeJobId;
    private int publishedPageCount;
    private Instant lastSuccessfulAt;
}
