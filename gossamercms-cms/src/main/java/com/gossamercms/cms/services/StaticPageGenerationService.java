package com.gossamercms.cms.services;

import com.gossamercms.cms.dtos.requests.StaticGenerationCompleteRequest;
import com.gossamercms.cms.dtos.requests.StaticGenerationHeartbeatRequest;
import com.gossamercms.cms.dtos.requests.StaticGenerationResultRequest;
import com.gossamercms.cms.dtos.responses.PageListResponse;
import com.gossamercms.cms.dtos.responses.StaticGenerationJobResponse;
import com.gossamercms.cms.dtos.responses.StaticGenerationManifestResponse;
import com.gossamercms.cms.dtos.responses.StaticGenerationPageResultResponse;
import com.gossamercms.cms.dtos.responses.StaticGenerationStatusResponse;
import com.gossamercms.cms.staticgen.PublishedPageSource;
import com.gossamercms.cms.staticgen.StaticGenerationAuthorization;
import com.gossamercms.cms.staticgen.StaticGenerationJob;
import com.gossamercms.cms.staticgen.StaticGenerationJobStore;
import com.gossamercms.cms.staticgen.StaticGenerationPageResult;
import com.gossamercms.cms.staticgen.StaticGenerationPageStatus;
import com.gossamercms.cms.staticgen.StaticGenerationPageTarget;
import com.gossamercms.cms.staticgen.StaticGenerationPaths;
import com.gossamercms.cms.staticgen.StaticGenerationProperties;
import com.gossamercms.cms.staticgen.StaticGenerationStatus;
import com.gossamercms.cms.staticgen.StaticGenerationWorkerClient;
import com.gossamercms.mvc.annotations.ModuleService;
import com.gossamercms.mvc.exceptions.ApiException;
import com.gossamercms.mvc.exceptions.NotFoundException;
import com.gossamercms.mvc.jwt.CurrentJwtUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@ModuleService
public class StaticPageGenerationService {
    private static final Logger log = LoggerFactory.getLogger(StaticPageGenerationService.class);
    private static final int MAX_ERROR_LENGTH = 4000;
    private final Object lock = new Object();
    private final StaticGenerationJobStore store;
    private final PublishedPageSource pages;
    private final StaticGenerationWorkerClient worker;
    private final StaticGenerationProperties properties;
    private final ObjectMapper objectMapper;

    public StaticPageGenerationService(
            StaticGenerationJobStore store,
            PublishedPageSource pages,
            StaticGenerationWorkerClient worker,
            StaticGenerationProperties properties,
            ObjectMapper objectMapper
    ) {
        this.store = store;
        this.pages = pages;
        this.worker = worker;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public StaticGenerationJobResponse start(CurrentJwtUser user) {
        StaticGenerationAuthorization.authorize(user);
        ensureConfigured();
        synchronized (lock) {
            failStaleJobs();
            if (store.findActive().isPresent()) {
                throw conflict();
            }
            Instant now = Instant.now();
            PreparedJob prepared = prepare(pages.listPublishedPages(), publicOrigin());
            StaticGenerationJob job = StaticGenerationJob.builder()
                    .id(UUID.randomUUID())
                    .status(StaticGenerationStatus.QUEUED)
                    .requestedBy(user.getUserId())
                    .requestedByIdentifier(user.getIdentifier())
                    .totalPages(prepared.totalPages())
                    .completedPages(0)
                    .failedPages(prepared.failures().size())
                    .manifest(writeManifest(prepared.targets()))
                    .startedAt(now)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            try {
                store.insert(job);
            } catch (DuplicateKeyException ex) {
                throw conflict();
            }
            for (StaticGenerationPageResult failure : prepared.failures()) {
                failure.setJobId(job.getId());
                store.upsertResult(failure);
            }
            try {
                worker.dispatch(job.getId());
                job.setStatus(StaticGenerationStatus.RUNNING);
                job.setUpdatedAt(Instant.now());
                store.update(job);
            } catch (RuntimeException ex) {
                log.warn("Static generation worker did not accept job {}", job.getId());
                job.setStatus(StaticGenerationStatus.FAILED);
                job.setCompletedAt(Instant.now());
                job.setUpdatedAt(job.getCompletedAt());
                job.setErrorSummary(ex.getMessage() == null
                        ? "The rendering worker did not accept the job."
                        : trim(ex.getMessage()));
                store.update(job);
            }
            return toResponse(reload(job.getId()));
        }
    }

    public StaticGenerationJobResponse get(CurrentJwtUser user, UUID jobId) {
        StaticGenerationAuthorization.authorize(user);
        return toResponse(require(jobId));
    }

    public StaticGenerationStatusResponse status(CurrentJwtUser user) {
        StaticGenerationAuthorization.authorize(user);
        StaticGenerationJob latest = store.findLatest().orElse(null);
        StaticGenerationJob active = store.findActive().orElse(null);
        StaticGenerationJob successful = store.findLatestSuccessful().orElse(null);
        return StaticGenerationStatusResponse.builder()
                .latest(latest == null ? null : toResponse(latest))
                .activeJobId(active == null ? null : active.getId())
                .publishedPageCount(pages.listPublishedPages().size())
                .lastSuccessfulAt(successful == null ? null : successful.getCompletedAt())
                .build();
    }

    public StaticGenerationManifestResponse manifest(String token, UUID jobId) {
        authorizeWorker(token);
        StaticGenerationJob job = requireActive(jobId);
        return StaticGenerationManifestResponse.builder()
                .jobId(job.getId())
                .publicOrigin(publicOrigin())
                .pages(readManifest(job.getManifest()))
                .build();
    }

    public StaticGenerationJobResponse heartbeat(String token, UUID jobId, StaticGenerationHeartbeatRequest request) {
        authorizeWorker(token);
        synchronized (lock) {
            StaticGenerationJob job = requireActive(jobId);
            String slug = request == null ? null : request.getCurrentPage();
            StaticGenerationPaths.requireSlug(slug);
            job.setCurrentPage(StaticGenerationPaths.isHomepage(slug) ? "home" : slug.trim());
            job.setStatus(StaticGenerationStatus.RUNNING);
            job.setUpdatedAt(Instant.now());
            store.update(job);
            return toResponse(job);
        }
    }

    public StaticGenerationJobResponse recordResult(String token, UUID jobId, StaticGenerationResultRequest request) {
        authorizeWorker(token);
        if (request == null) {
            throw badRequest("A page result is required.");
        }
        synchronized (lock) {
            StaticGenerationJob job = requireActive(jobId);
            StaticGenerationPageTarget target = targetFor(job, request.getSlug());
            StaticGenerationPageStatus status = parsePageStatus(request.getStatus());
            Instant now = Instant.now();
            store.upsertResult(StaticGenerationPageResult.builder()
                    .id(UUID.randomUUID())
                    .jobId(jobId)
                    .pageId(target.getPageId())
                    .slug(target.getSlug())
                    .pageUrl(target.getPageUrl())
                    .status(status)
                    .errorDetails(status == StaticGenerationPageStatus.FAILED
                            ? trim(request.getErrorDetails())
                            : null)
                    .generatedAt(request.getGeneratedAt() == null ? now : request.getGeneratedAt())
                    .createdAt(now)
                    .build());
            refreshCounts(job);
            job.setCurrentPage(target.getSlug());
            job.setStatus(StaticGenerationStatus.RUNNING);
            job.setUpdatedAt(now);
            store.update(job);
            return toResponse(job);
        }
    }

    public StaticGenerationJobResponse complete(String token, UUID jobId, StaticGenerationCompleteRequest request) {
        authorizeWorker(token);
        synchronized (lock) {
            StaticGenerationJob job = require(jobId);
            if (!job.getStatus().isActive()) {
                return toResponse(job);
            }
            recordMissing(job);
            refreshCounts(job);
            boolean workerFailed = request != null && "FAILED".equals(blankToEmpty(request.getStatus()));
            if (workerFailed) {
                job.setStatus(StaticGenerationStatus.FAILED);
            } else if (job.getFailedPages() > 0) {
                job.setStatus(StaticGenerationStatus.COMPLETED_WITH_ERRORS);
            } else {
                job.setStatus(StaticGenerationStatus.COMPLETED);
            }
            job.setErrorSummary(request == null ? job.getErrorSummary() : trim(request.getErrorSummary()));
            job.setOrphanedRoutes(sanitizeOrphans(request == null ? List.of() : request.getOrphanedRoutes()));
            job.setCurrentPage(null);
            Instant now = Instant.now();
            job.setCompletedAt(now);
            job.setUpdatedAt(now);
            store.update(job);
            return toResponse(job);
        }
    }

    public void markInterruptedJobs() {
        int updated = store.markInterrupted(Instant.now());
        if (updated > 0) {
            log.warn("Marked {} interrupted static generation job(s) as failed", updated);
        }
    }

    public void failStaleJobs() {
        Duration staleAfter = properties.getStaleAfter() == null
                ? Duration.ofMinutes(45)
                : properties.getStaleAfter();
        Instant now = Instant.now();
        int updated = store.failStale(now.minus(staleAfter), now);
        if (updated > 0) {
            log.warn("Marked {} stale static generation job(s) as failed", updated);
        }
    }

    private void recordMissing(StaticGenerationJob job) {
        Set<String> reported = new LinkedHashSet<>();
        for (StaticGenerationPageResult result : store.results(job.getId())) {
            reported.add(result.getSlug());
        }
        Instant now = Instant.now();
        for (StaticGenerationPageTarget target : readManifest(job.getManifest())) {
            if (reported.contains(target.getSlug())) {
                continue;
            }
            store.upsertResult(StaticGenerationPageResult.builder()
                    .id(UUID.randomUUID())
                    .jobId(job.getId())
                    .pageId(target.getPageId())
                    .slug(target.getSlug())
                    .pageUrl(target.getPageUrl())
                    .status(StaticGenerationPageStatus.FAILED)
                    .errorDetails("The worker did not report a result for this page.")
                    .generatedAt(now)
                    .createdAt(now)
                    .build());
        }
    }

    private void refreshCounts(StaticGenerationJob job) {
        int completed = 0;
        int failed = 0;
        for (StaticGenerationPageResult result : store.results(job.getId())) {
            if (result.getStatus() == StaticGenerationPageStatus.SUCCEEDED) {
                completed++;
            } else if (result.getStatus() == StaticGenerationPageStatus.FAILED) {
                failed++;
            }
        }
        job.setCompletedPages(completed);
        job.setFailedPages(failed);
    }

    private StaticGenerationPageTarget targetFor(StaticGenerationJob job, String slug) {
        StaticGenerationPaths.requireSlug(slug);
        String normalized = StaticGenerationPaths.isHomepage(slug) ? "home" : slug.trim();
        for (StaticGenerationPageTarget target : readManifest(job.getManifest())) {
            if (target.getSlug().equals(normalized)) {
                return target;
            }
        }
        throw badRequest("That page is not part of this generation job.");
    }

    private StaticGenerationJob requireActive(UUID jobId) {
        StaticGenerationJob job = require(jobId);
        if (!job.getStatus().isActive()) {
            throw conflict();
        }
        return job;
    }

    private StaticGenerationJob require(UUID jobId) {
        return store.findById(jobId).orElseThrow(() -> new NotFoundException(String.valueOf(jobId)));
    }

    private StaticGenerationJob reload(UUID jobId) {
        return store.findById(jobId).orElseThrow(() -> new NotFoundException(String.valueOf(jobId)));
    }

    private void ensureConfigured() {
        if (!properties.isEnabled()
                || properties.getInternalToken() == null
                || properties.getInternalToken().isBlank()
                || properties.getWorkerBaseUrl() == null
                || properties.getWorkerBaseUrl().isBlank()) {
            throw new ApiException(
                    "STATIC_GENERATION_DISABLED",
                    "Static page generation is not configured.",
                    HttpStatus.SERVICE_UNAVAILABLE.value()
            );
        }
    }

    public void authorizeWorker(String header) {
        String expected = properties.getInternalToken() == null ? "" : properties.getInternalToken();
        String presented = header == null ? "" : header.trim();
        if (presented.regionMatches(true, 0, "Bearer ", 0, 7)) {
            presented = presented.substring(7).trim();
        }
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        byte[] presentedBytes = presented.getBytes(StandardCharsets.UTF_8);
        if (expected.isBlank() || !MessageDigest.isEqual(expectedBytes, presentedBytes)) {
            throw new com.gossamercms.mvc.exceptions.UnauthorizedStatusException();
        }
    }

    private PreparedJob prepare(List<PageListResponse> published, String origin) {
        List<StaticGenerationPageTarget> targets = new ArrayList<>();
        List<StaticGenerationPageResult> failures = new ArrayList<>();
        Set<String> paths = new LinkedHashSet<>();
        Instant now = Instant.now();
        for (PageListResponse page : published) {
            try {
                StaticGenerationPageTarget target = targetFrom(page, origin);
                if (!paths.add(target.getPath())) {
                    failures.add(failure(page, target.getPageUrl(), "A published page already uses this route.", now));
                } else {
                    targets.add(target);
                }
            } catch (IllegalArgumentException ex) {
                failures.add(failure(page, null, "The page slug cannot be written to the public site.", now));
            }
        }
        return new PreparedJob(published.size(), targets, failures);
    }

    private StaticGenerationPageTarget targetFrom(PageListResponse page, String origin) {
        StaticGenerationPaths.requireSlug(page.getSlug());
        boolean home = StaticGenerationPaths.isHomepage(page.getSlug());
        String slug = home ? "home" : page.getSlug().trim();
        String path = home ? "/" : "/" + slug;
        String canonical = origin + path;
        return StaticGenerationPageTarget.builder()
                .pageId(page.getId())
                .slug(slug)
                .path(path)
                .pageUrl(canonical)
                .expectedTitle(firstText(page.getSeoTitle(), page.getTitle()))
                .expectedDescription(firstText(page.getSeoDescription(), page.getDescription()))
                .canonicalUrl(canonical)
                .build();
    }

    private StaticGenerationPageResult failure(PageListResponse page, String pageUrl, String error, Instant now) {
        String slug = page.getSlug() == null ? "" : page.getSlug().trim();
        return StaticGenerationPageResult.builder()
                .id(UUID.randomUUID())
                .pageId(page.getId())
                .slug(slug.isEmpty() ? "invalid" : slug)
                .pageUrl(pageUrl)
                .status(StaticGenerationPageStatus.FAILED)
                .errorDetails(error)
                .generatedAt(now)
                .createdAt(now)
                .build();
    }

    private String writeManifest(List<StaticGenerationPageTarget> targets) {
        try {
            return objectMapper.writeValueAsString(targets);
        } catch (Exception ex) {
            throw new ApiException(
                    "STATIC_GENERATION_FAILED",
                    "The generation job could not be saved.",
                    HttpStatus.INTERNAL_SERVER_ERROR.value()
            );
        }
    }

    private List<StaticGenerationPageTarget> readManifest(String manifest) {
        if (manifest == null || manifest.isBlank()) {
            return List.of();
        }
        try {
            List<StaticGenerationPageTarget> targets = objectMapper.readValue(
                    manifest,
                    new TypeReference<List<StaticGenerationPageTarget>>() {}
            );
            return targets == null ? List.of() : targets;
        } catch (Exception ex) {
            throw new ApiException(
                    "STATIC_GENERATION_FAILED",
                    "The generation job could not be read.",
                    HttpStatus.INTERNAL_SERVER_ERROR.value()
            );
        }
    }

    private StaticGenerationJobResponse toResponse(StaticGenerationJob job) {
        Instant end = job.getCompletedAt() != null ? job.getCompletedAt() : Instant.now();
        Long duration = job.getStartedAt() == null ? null : Duration.between(job.getStartedAt(), end).toMillis();
        int processed = job.getCompletedPages() + job.getFailedPages();
        int progress = job.getTotalPages() == 0
                ? (job.getStatus().isActive() ? 0 : 100)
                : Math.min(100, (int) Math.floor((processed * 100.0) / job.getTotalPages()));
        List<StaticGenerationPageResultResponse> results = store.results(job.getId()).stream()
                .map(result -> StaticGenerationPageResultResponse.builder()
                        .pageId(result.getPageId())
                        .slug(result.getSlug())
                        .pageUrl(result.getPageUrl())
                        .status(result.getStatus().name())
                        .generatedAt(result.getGeneratedAt())
                        .errorDetails(result.getErrorDetails())
                        .build())
                .toList();
        return StaticGenerationJobResponse.builder()
                .jobId(job.getId())
                .requestedBy(job.getRequestedByIdentifier())
                .status(job.getStatus().name())
                .totalPages(job.getTotalPages())
                .completedPages(job.getCompletedPages())
                .failedPages(job.getFailedPages())
                .currentPage(job.getCurrentPage())
                .progressPercent(progress)
                .startedAt(job.getStartedAt())
                .completedAt(job.getCompletedAt())
                .durationMillis(duration)
                .errorSummary(job.getErrorSummary())
                .orphanedRoutes(splitOrphans(job.getOrphanedRoutes()))
                .results(results)
                .build();
    }

    private String sanitizeOrphans(List<String> routes) {
        if (routes == null || routes.isEmpty()) {
            return null;
        }
        List<String> clean = new ArrayList<>();
        for (String route : routes) {
            if (route == null) {
                continue;
            }
            String value = route.trim();
            if (value.equals("/") || StaticGenerationPaths.SLUG.matcher(value.replaceFirst("^/", "")).matches()
                    && value.startsWith("/")
                    && !value.contains("..")
                    && !value.contains("\\")) {
                clean.add(value);
            }
        }
        return clean.isEmpty() ? null : String.join("\n", clean);
    }

    private List<String> splitOrphans(String routes) {
        if (routes == null || routes.isBlank()) {
            return List.of();
        }
        return Arrays.stream(routes.split("\n")).filter(value -> !value.isBlank()).toList();
    }

    private static StaticGenerationPageStatus parsePageStatus(String status) {
        try {
            return StaticGenerationPageStatus.parse(status);
        } catch (IllegalArgumentException ex) {
            throw badRequest("Page status must be SUCCEEDED or FAILED.");
        }
    }

    private String publicOrigin() {
        String origin = properties.getPublicOrigin() == null
                ? "https://quantumunit.com"
                : properties.getPublicOrigin().trim();
        return origin.replaceAll("/+$", "");
    }

    private static String firstText(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) {
            return preferred.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return "";
    }

    private static String trim(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= MAX_ERROR_LENGTH) {
            return trimmed;
        }
        return trimmed.substring(0, MAX_ERROR_LENGTH);
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static ApiException conflict() {
        return new ApiException(
                "JOB_ALREADY_RUNNING",
                "A static page generation job is already queued or running.",
                HttpStatus.CONFLICT.value()
        );
    }

    private static ApiException badRequest(String message) {
        return new ApiException("BAD_REQUEST", message, HttpStatus.BAD_REQUEST.value());
    }

    private record PreparedJob(
            int totalPages,
            List<StaticGenerationPageTarget> targets,
            List<StaticGenerationPageResult> failures
    ) {}
}
