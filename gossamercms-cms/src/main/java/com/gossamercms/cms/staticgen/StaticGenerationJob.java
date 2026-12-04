package com.gossamercms.cms.staticgen;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class StaticGenerationJob {
    private UUID id;
    private StaticGenerationStatus status;
    private UUID requestedBy;
    private String requestedByIdentifier;
    private int totalPages;
    private int completedPages;
    private int failedPages;
    private String currentPage;
    private String errorSummary;
    private String orphanedRoutes;
    private String manifest;
    private Instant startedAt;
    private Instant completedAt;
    private Instant createdAt;
    private Instant updatedAt;
}
