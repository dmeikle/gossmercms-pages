package com.gossamercms.cms.dtos.responses;

import com.gossamercms.cms.staticgen.StaticGenerationPageTarget;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@Builder
public class StaticGenerationManifestResponse {
    private UUID jobId;
    private String publicOrigin;
    private List<StaticGenerationPageTarget> pages;
}
