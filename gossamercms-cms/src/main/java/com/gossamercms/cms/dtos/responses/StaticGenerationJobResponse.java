package com.gossamercms.cms.dtos.responses;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class StaticGenerationJobResponse {
    private UUID jobId;
    private String requestedBy;
    private String status;
    private int totalPages;
    private int completedPages;
    private int failedPages;
    private String currentPage;
    private int progressPercent;
    private Instant startedAt;
    private Instant completedAt;
    private Long durationMillis;
    private String errorSummary;
    private List<String> orphanedRoutes;
    private List<StaticGenerationPageResultResponse> results;
}
