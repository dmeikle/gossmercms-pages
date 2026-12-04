package com.gossamercms.cms.staticgen;

import com.gossamercms.cms.dtos.requests.StaticGenerationCompleteRequest;
import com.gossamercms.cms.dtos.requests.StaticGenerationResultRequest;
import com.gossamercms.cms.dtos.responses.PageListResponse;
import com.gossamercms.cms.dtos.responses.StaticGenerationJobResponse;
import com.gossamercms.cms.services.StaticPageGenerationService;
import com.gossamercms.mvc.exceptions.ApiException;
import com.gossamercms.mvc.exceptions.UnauthorizedStatusException;
import com.gossamercms.mvc.jwt.CurrentJwtUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaticPageGenerationServiceTest {
    private MemoryStore store;
    private List<PageListResponse> published;
    private AtomicBoolean workerFails;
    private List<UUID> dispatched;
    private StaticPageGenerationService service;

    @BeforeEach
    void setUp() {
        store = new MemoryStore();
        published = new ArrayList<>();
        published.add(page("home", "Home", "Welcome"));
        published.add(page("web-design", "Web Design", "Design services"));
        workerFails = new AtomicBoolean(false);
        dispatched = new CopyOnWriteArrayList<>();
        StaticGenerationProperties properties = new StaticGenerationProperties();
        properties.setInternalToken("internal-token");
        properties.setWorkerBaseUrl("http://quantum-prerender:8095");
        properties.setPublicOrigin("https://quantumunit.com");
        properties.setStaleAfter(Duration.ofMinutes(45));
        service = new StaticPageGenerationService(
                store,
                () -> List.copyOf(published),
                jobId -> {
                    if (workerFails.get()) {
                        throw new ApiException("WORKER_UNAVAILABLE", "The rendering worker could not be reached.", 502);
                    }
                    dispatched.add(jobId);
                },
                properties,
                new ObjectMapper()
        );
    }

    @Test
    void rejectsAnonymousAndUnauthorizedAdministrators() {
        assertThrows(UnauthorizedStatusException.class, () -> service.start(null));
        assertThrows(UnauthorizedStatusException.class, () -> service.start(user(null, new String[]{"content-manager"}, new String[0])));
        ApiException forbidden = assertThrows(ApiException.class, () -> service.start(user(UUID.randomUUID(), new String[]{"customer"}, new String[0])));
        assertEquals(403, forbidden.getStatus());
    }

    @Test
    void createsOneJobAndRejectsASecondWhileItIsRunning() {
        StaticGenerationJobResponse first = service.start(admin());
        assertEquals("RUNNING", first.getStatus());
        assertEquals(2, first.getTotalPages());
        assertEquals(1, dispatched.size());
        ApiException conflict = assertThrows(ApiException.class, () -> service.start(admin()));
        assertEquals(409, conflict.getStatus());
        assertEquals(1, dispatched.size());
    }

    @Test
    void recordsProgressPartialFailureAndKeepsHistoryAfterANewServiceInstance() {
        StaticGenerationJobResponse started = service.start(admin());
        StaticGenerationResultRequest success = new StaticGenerationResultRequest();
        success.setSlug("home");
        success.setStatus("SUCCEEDED");
        service.recordResult("Bearer internal-token", started.getJobId(), success);

        StaticGenerationResultRequest failure = new StaticGenerationResultRequest();
        failure.setSlug("web-design");
        failure.setStatus("FAILED");
        failure.setErrorDetails("Timed out waiting for CMS content");
        StaticGenerationJobResponse running = service.recordResult("internal-token", started.getJobId(), failure);
        assertEquals(1, running.getCompletedPages());
        assertEquals(1, running.getFailedPages());
        assertEquals(100, running.getProgressPercent());

        StaticGenerationJobResponse finished = service.complete("Bearer internal-token", started.getJobId(), new StaticGenerationCompleteRequest());
        assertEquals("COMPLETED_WITH_ERRORS", finished.getStatus());
        assertEquals("Timed out waiting for CMS content", finished.getResults().get(1).getErrorDetails());

        StaticPageGenerationService restarted = new StaticPageGenerationService(
                store,
                () -> List.copyOf(published),
                jobId -> dispatched.add(jobId),
                configuredProperties(),
                new ObjectMapper()
        );
        assertEquals(started.getJobId(), restarted.status(admin()).getLatest().getJobId());
        assertEquals("COMPLETED_WITH_ERRORS", restarted.get(admin(), started.getJobId()).getStatus());
    }

    @Test
    void marksAWorkerCommunicationFailureWithoutLeavingTheJobActive() {
        workerFails.set(true);
        StaticGenerationJobResponse failed = service.start(admin());
        assertEquals("FAILED", failed.getStatus());
        assertTrue(failed.getErrorSummary().contains("could not be reached"));
        assertFalse(store.findActive().isPresent());
        assertEquals(0, dispatched.size());
    }

    @Test
    void marksAnInterruptedJobFailedAndAllowsAnotherGeneration() {
        service.start(admin());
        service.markInterruptedJobs();
        assertEquals("FAILED", service.status(admin()).getLatest().getStatus());
        assertTrue(service.status(admin()).getLatest().getErrorSummary().contains("interrupted"));
        StaticGenerationJobResponse next = service.start(admin());
        assertEquals("RUNNING", next.getStatus());
    }

    @Test
    void recordsAnInvalidSlugWithoutSendingItToTheWorkerManifest() {
        published.add(page("../secrets", "Bad", "Nope"));
        StaticGenerationJobResponse started = service.start(admin());
        assertEquals(1, started.getFailedPages());
        assertEquals(2, service.manifest("Bearer internal-token", started.getJobId()).getPages().size());
        assertTrue(service.manifest("Bearer internal-token", started.getJobId()).getPages().stream()
                .noneMatch(page -> page.getSlug().contains("..")));
    }

    @Test
    void keepsAFatalWorkerFailureFromBeingReportedAsCompleted() {
        StaticGenerationJobResponse started = service.start(admin());
        StaticGenerationCompleteRequest request = new StaticGenerationCompleteRequest();
        request.setStatus("FAILED");
        request.setErrorSummary("The clean application shell is missing.");
        StaticGenerationJobResponse failed = service.complete("Bearer internal-token", started.getJobId(), request);
        assertEquals("FAILED", failed.getStatus());
        assertEquals(2, failed.getFailedPages());
        assertEquals(0, failed.getCompletedPages());
    }

    @Test
    void rejectsAWorkerCallWithoutTheInternalToken() {
        StaticGenerationJobResponse started = service.start(admin());
        assertThrows(UnauthorizedStatusException.class, () -> service.manifest(null, started.getJobId()));
        assertThrows(UnauthorizedStatusException.class, () -> service.manifest("Bearer wrong", started.getJobId()));
    }

    private StaticGenerationProperties configuredProperties() {
        StaticGenerationProperties properties = new StaticGenerationProperties();
        properties.setInternalToken("internal-token");
        properties.setWorkerBaseUrl("http://quantum-prerender:8095");
        properties.setPublicOrigin("https://quantumunit.com");
        properties.setStaleAfter(Duration.ofMinutes(45));
        return properties;
    }

    private static PageListResponse page(String slug, String title, String description) {
        return PageListResponse.builder()
                .id(UUID.randomUUID())
                .slug(slug)
                .title(title)
                .description(description)
                .status("published")
                .build();
    }

    private static CurrentJwtUser admin() {
        return user(UUID.randomUUID(), new String[]{"content-manager"}, new String[]{"content.publish"});
    }

    private static CurrentJwtUser user(UUID id, String[] roles, String[] permissions) {
        return new CurrentJwtUser() {
            @Override
            public UUID getUserId() {
                return id;
            }

            @Override
            public String getIdentifier() {
                return "admin@example.com";
            }

            @Override
            public String getSessionId() {
                return "session";
            }

            @Override
            public String[] getRoles() {
                return roles;
            }

            @Override
            public String[] getPermissions() {
                return permissions;
            }

            @Override
            public UUID getUserContextId() {
                return UUID.randomUUID();
            }
        };
    }

    private static final class MemoryStore implements StaticGenerationJobStore {
        private final List<StaticGenerationJob> jobs = new ArrayList<>();
        private final List<StaticGenerationPageResult> results = new ArrayList<>();

        @Override
        public synchronized Optional<StaticGenerationJob> findActive() {
            return jobs.stream().filter(job -> job.getStatus().isActive()).findFirst();
        }

        @Override
        public synchronized Optional<StaticGenerationJob> findLatest() {
            return jobs.stream().reduce((first, second) -> second);
        }

        @Override
        public synchronized Optional<StaticGenerationJob> findLatestSuccessful() {
            return jobs.stream()
                    .filter(job -> job.getStatus() == StaticGenerationStatus.COMPLETED)
                    .reduce((first, second) -> second);
        }

        @Override
        public synchronized Optional<StaticGenerationJob> findById(UUID id) {
            return jobs.stream().filter(job -> job.getId().equals(id)).findFirst();
        }

        @Override
        public synchronized void insert(StaticGenerationJob job) {
            if (job.getStatus().isActive() && findActive().isPresent()) {
                throw new org.springframework.dao.DuplicateKeyException("active job");
            }
            jobs.add(copy(job));
        }

        @Override
        public synchronized void update(StaticGenerationJob job) {
            for (int index = 0; index < jobs.size(); index++) {
                if (jobs.get(index).getId().equals(job.getId())) {
                    jobs.set(index, copy(job));
                }
            }
        }

        @Override
        public synchronized void upsertResult(StaticGenerationPageResult result) {
            results.removeIf(existing -> existing.getJobId().equals(result.getJobId()) && existing.getSlug().equals(result.getSlug()));
            results.add(result);
        }

        @Override
        public synchronized List<StaticGenerationPageResult> results(UUID jobId) {
            return results.stream().filter(result -> result.getJobId().equals(jobId)).toList();
        }

        @Override
        public synchronized int markInterrupted(Instant now) {
            int count = 0;
            for (StaticGenerationJob job : jobs) {
                if (job.getStatus().isActive()) {
                    job.setStatus(StaticGenerationStatus.FAILED);
                    job.setErrorSummary("Generation was interrupted before it finished. Pages already written were kept.");
                    job.setCompletedAt(now);
                    job.setUpdatedAt(now);
                    count++;
                }
            }
            return count;
        }

        @Override
        public synchronized int failStale(Instant cutoff, Instant now) {
            int count = 0;
            for (StaticGenerationJob job : jobs) {
                if (job.getStatus().isActive() && job.getUpdatedAt().isBefore(cutoff)) {
                    job.setStatus(StaticGenerationStatus.FAILED);
                    job.setErrorSummary("Generation timed out before the worker finished. Pages already written were kept.");
                    job.setCompletedAt(now);
                    job.setUpdatedAt(now);
                    count++;
                }
            }
            return count;
        }

        private static StaticGenerationJob copy(StaticGenerationJob job) {
            return StaticGenerationJob.builder()
                    .id(job.getId())
                    .status(job.getStatus())
                    .requestedBy(job.getRequestedBy())
                    .requestedByIdentifier(job.getRequestedByIdentifier())
                    .totalPages(job.getTotalPages())
                    .completedPages(job.getCompletedPages())
                    .failedPages(job.getFailedPages())
                    .currentPage(job.getCurrentPage())
                    .errorSummary(job.getErrorSummary())
                    .orphanedRoutes(job.getOrphanedRoutes())
                    .manifest(job.getManifest())
                    .startedAt(job.getStartedAt())
                    .completedAt(job.getCompletedAt())
                    .createdAt(job.getCreatedAt())
                    .updatedAt(job.getUpdatedAt())
                    .build();
        }
    }
}
