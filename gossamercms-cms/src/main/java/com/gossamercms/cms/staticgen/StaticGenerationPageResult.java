package com.gossamercms.cms.staticgen;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class StaticGenerationPageResult {
    private UUID id;
    private UUID jobId;
    private UUID pageId;
    private String slug;
    private String pageUrl;
    private StaticGenerationPageStatus status;
    private String errorDetails;
    private Instant generatedAt;
    private Instant createdAt;
}
