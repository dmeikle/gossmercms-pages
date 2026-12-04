package com.gossamercms.cms.staticgen;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaticGenerationJobStore {
    Optional<StaticGenerationJob> findActive();

    Optional<StaticGenerationJob> findLatest();

    Optional<StaticGenerationJob> findLatestSuccessful();

    Optional<StaticGenerationJob> findById(UUID id);

    void insert(StaticGenerationJob job);

    void update(StaticGenerationJob job);

    void upsertResult(StaticGenerationPageResult result);

    List<StaticGenerationPageResult> results(UUID jobId);

    int markInterrupted(java.time.Instant now);

    int failStale(java.time.Instant cutoff, java.time.Instant now);
}
