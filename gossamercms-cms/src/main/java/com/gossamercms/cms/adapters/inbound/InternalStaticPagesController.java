package com.gossamercms.cms.adapters.inbound;

import com.gossamercms.cms.dtos.requests.StaticGenerationCompleteRequest;
import com.gossamercms.cms.dtos.requests.StaticGenerationHeartbeatRequest;
import com.gossamercms.cms.dtos.requests.StaticGenerationResultRequest;
import com.gossamercms.cms.dtos.responses.StaticGenerationJobResponse;
import com.gossamercms.cms.dtos.responses.StaticGenerationManifestResponse;
import com.gossamercms.cms.services.StaticPageGenerationService;
import com.gossamercms.mvc.http.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/cms/static-pages/jobs")
public class InternalStaticPagesController {
    private final StaticPageGenerationService generationService;

    public InternalStaticPagesController(StaticPageGenerationService generationService) {
        this.generationService = generationService;
    }

    @GetMapping("/{jobId}/manifest")
    public ApiResponse<StaticGenerationManifestResponse> manifest(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("jobId") UUID jobId
    ) {
        return ApiResponse.ok(generationService.manifest(authorization, jobId));
    }

    @PostMapping("/{jobId}/heartbeat")
    public ApiResponse<StaticGenerationJobResponse> heartbeat(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("jobId") UUID jobId,
            @RequestBody StaticGenerationHeartbeatRequest request
    ) {
        return ApiResponse.ok(generationService.heartbeat(authorization, jobId, request));
    }

    @PostMapping("/{jobId}/results")
    public ApiResponse<StaticGenerationJobResponse> result(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("jobId") UUID jobId,
            @RequestBody StaticGenerationResultRequest request
    ) {
        return ApiResponse.ok(generationService.recordResult(authorization, jobId, request));
    }

    @PostMapping("/{jobId}/complete")
    public ApiResponse<StaticGenerationJobResponse> complete(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("jobId") UUID jobId,
            @RequestBody(required = false) StaticGenerationCompleteRequest request
    ) {
        return ApiResponse.ok(generationService.complete(authorization, jobId, request));
    }
}
