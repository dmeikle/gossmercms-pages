package com.gossamercms.cms.dtos.requests;

import lombok.Data;

import java.util.List;

@Data
public class StaticGenerationCompleteRequest {
    private String status;
    private String errorSummary;
    private List<String> orphanedRoutes;
}
