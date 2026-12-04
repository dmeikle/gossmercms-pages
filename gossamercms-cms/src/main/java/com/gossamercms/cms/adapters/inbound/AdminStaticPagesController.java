package com.gossamercms.cms.adapters.inbound;

import com.gossamercms.cms.dtos.responses.StaticGenerationJobResponse;
import com.gossamercms.cms.dtos.responses.StaticGenerationStatusResponse;
import com.gossamercms.cms.services.StaticPageGenerationService;
import com.gossamercms.mvc.annotations.CurrentUser;
import com.gossamercms.mvc.http.ApiResponse;
import com.gossamercms.mvc.jwt.CurrentJwtUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/admin/cms/static-pages")
public class AdminStaticPagesController {
    private final StaticPageGenerationService generationService;

    public AdminStaticPagesController(StaticPageGenerationService generationService) {
        this.generationService = generationService;
    }

    @PostMapping("/regenerate")
    public ApiResponse<StaticGenerationJobResponse> regenerate(@CurrentUser CurrentJwtUser user) {
        return ApiResponse.ok(generationService.start(user));
    }

    @GetMapping("/regenerate/{jobId}")
    public ApiResponse<StaticGenerationJobResponse> job(
            @CurrentUser CurrentJwtUser user,
            @PathVariable("jobId") UUID jobId
    ) {
        return ApiResponse.ok(generationService.get(user, jobId));
    }

    @GetMapping("/status")
    public ApiResponse<StaticGenerationStatusResponse> status(@CurrentUser CurrentJwtUser user) {
        return ApiResponse.ok(generationService.status(user));
    }
}
