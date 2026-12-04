package com.gossamercms.cms.dtos.requests;

import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class StaticGenerationResultRequest {
    private UUID pageId;
    private String slug;
    private String status;
    private String errorDetails;
    private Instant generatedAt;
}
