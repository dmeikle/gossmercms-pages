package com.gossamercms.cms.dtos.responses;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class StaticGenerationPageResultResponse {
    private UUID pageId;
    private String slug;
    private String pageUrl;
    private String status;
    private Instant generatedAt;
    private String errorDetails;
}
