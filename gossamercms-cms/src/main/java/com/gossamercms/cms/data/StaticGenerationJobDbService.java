package com.gossamercms.cms.data;

import com.gossamercms.cms.staticgen.StaticGenerationJob;
import com.gossamercms.cms.staticgen.StaticGenerationJobStore;
import com.gossamercms.cms.staticgen.StaticGenerationPageResult;
import com.gossamercms.cms.staticgen.StaticGenerationPageStatus;
import com.gossamercms.cms.staticgen.StaticGenerationStatus;
import com.gossamercms.mvc.annotations.ModuleDbService;
import com.gossamercms.mvc.data.DataSourceManager;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ModuleDbService
public class StaticGenerationJobDbService implements StaticGenerationJobStore {
    private static final String DATASOURCE = "postgres";
    private final DataSourceManager dataSourceManager;

    public StaticGenerationJobDbService(DataSourceManager dataSourceManager) {
        this.dataSourceManager = dataSourceManager;
    }

    @Override
    public Optional<StaticGenerationJob> findActive() {
        return findOne("""
                SELECT * FROM cms_static_generation_jobs
                WHERE status IN ('QUEUED', 'RUNNING')
                ORDER BY "createdAt" DESC
                LIMIT 1
                """);
    }

    @Override
    public Optional<StaticGenerationJob> findLatest() {
        return findOne("""
                SELECT * FROM cms_static_generation_jobs
                ORDER BY "createdAt" DESC
                LIMIT 1
                """);
    }

    @Override
    public Optional<StaticGenerationJob> findLatestSuccessful() {
        return findOne("""
                SELECT * FROM cms_static_generation_jobs
                WHERE status = 'COMPLETED'
                ORDER BY "completedAt" DESC NULLS LAST
                LIMIT 1
                """);
    }

    @Override
    public Optional<StaticGenerationJob> findById(UUID id) {
        return findOne("""
                SELECT * FROM cms_static_generation_jobs
                WHERE id = :id
                """, new MapSqlParameterSource("id", id));
    }

    @Override
    public void insert(StaticGenerationJob job) {
        jdbc().update("""
                INSERT INTO cms_static_generation_jobs (
                    id, status, "requestedBy", "requestedByIdentifier",
                    "totalPages", "completedPages", "failedPages", "currentPage",
                    "errorSummary", "orphanedRoutes", manifest,
                    "startedAt", "completedAt", "createdAt", "updatedAt"
                ) VALUES (
                    :id, :status, :requestedBy, :requestedByIdentifier,
                    :totalPages, :completedPages, :failedPages, :currentPage,
                    :errorSummary, :orphanedRoutes, :manifest,
                    :startedAt, :completedAt, :createdAt, :updatedAt
                )
                """, parameters(job));
    }

    @Override
    public void update(StaticGenerationJob job) {
        jdbc().update("""
                UPDATE cms_static_generation_jobs
                SET status = :status,
                    "requestedBy" = :requestedBy,
                    "requestedByIdentifier" = :requestedByIdentifier,
                    "totalPages" = :totalPages,
                    "completedPages" = :completedPages,
                    "failedPages" = :failedPages,
                    "currentPage" = :currentPage,
                    "errorSummary" = :errorSummary,
                    "orphanedRoutes" = :orphanedRoutes,
                    manifest = :manifest,
                    "startedAt" = :startedAt,
                    "completedAt" = :completedAt,
                    "updatedAt" = :updatedAt
                WHERE id = :id
                """, parameters(job));
    }

    @Override
    public void upsertResult(StaticGenerationPageResult result) {
        jdbc().update("""
                INSERT INTO cms_static_generation_results (
                    id, "jobId", "pageId", slug, "pageUrl", status,
                    "errorDetails", "generatedAt", "createdAt"
                ) VALUES (
                    :id, :jobId, :pageId, :slug, :pageUrl, :status,
                    :errorDetails, :generatedAt, :createdAt
                )
                ON CONFLICT ("jobId", slug) DO UPDATE SET
                    "pageId" = EXCLUDED."pageId",
                    "pageUrl" = EXCLUDED."pageUrl",
                    status = EXCLUDED.status,
                    "errorDetails" = EXCLUDED."errorDetails",
                    "generatedAt" = EXCLUDED."generatedAt"
                """, new MapSqlParameterSource()
                .addValue("id", result.getId())
                .addValue("jobId", result.getJobId())
                .addValue("pageId", result.getPageId())
                .addValue("slug", result.getSlug())
                .addValue("pageUrl", result.getPageUrl())
                .addValue("status", result.getStatus().name())
                .addValue("errorDetails", result.getErrorDetails())
                .addValue("generatedAt", timestamp(result.getGeneratedAt()))
                .addValue("createdAt", timestamp(result.getCreatedAt())));
    }

    @Override
    public List<StaticGenerationPageResult> results(UUID jobId) {
        return jdbc().query("""
                SELECT * FROM cms_static_generation_results
                WHERE "jobId" = :jobId
                ORDER BY "createdAt" ASC, slug ASC
                """, new MapSqlParameterSource("jobId", jobId), this::mapResult);
    }

    @Override
    public int markInterrupted(Instant now) {
        return jdbc().update("""
                UPDATE cms_static_generation_jobs
                SET status = 'FAILED',
                    "errorSummary" = :message,
                    "completedAt" = :now,
                    "updatedAt" = :now,
                    "currentPage" = NULL
                WHERE status IN ('QUEUED', 'RUNNING')
                """, new MapSqlParameterSource()
                .addValue("now", timestamp(now))
                .addValue("message", "Generation was interrupted before it finished. Pages already written were kept."));
    }

    @Override
    public int failStale(Instant cutoff, Instant now) {
        return jdbc().update("""
                UPDATE cms_static_generation_jobs
                SET status = 'FAILED',
                    "errorSummary" = :message,
                    "completedAt" = :now,
                    "updatedAt" = :now,
                    "currentPage" = NULL
                WHERE status IN ('QUEUED', 'RUNNING')
                  AND "updatedAt" < :cutoff
                """, new MapSqlParameterSource()
                .addValue("now", timestamp(now))
                .addValue("cutoff", timestamp(cutoff))
                .addValue("message", "Generation timed out before the worker finished. Pages already written were kept."));
    }

    private Optional<StaticGenerationJob> findOne(String sql) {
        return findOne(sql, new MapSqlParameterSource());
    }

    private Optional<StaticGenerationJob> findOne(String sql, MapSqlParameterSource parameters) {
        try {
            return Optional.ofNullable(jdbc().queryForObject(sql, parameters, this::mapJob));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private StaticGenerationJob mapJob(ResultSet rs, int rowNum) throws SQLException {
        return StaticGenerationJob.builder()
                .id(rs.getObject("id", UUID.class))
                .status(StaticGenerationStatus.parse(rs.getString("status")))
                .requestedBy(rs.getObject("requestedBy", UUID.class))
                .requestedByIdentifier(rs.getString("requestedByIdentifier"))
                .totalPages(rs.getInt("totalPages"))
                .completedPages(rs.getInt("completedPages"))
                .failedPages(rs.getInt("failedPages"))
                .currentPage(rs.getString("currentPage"))
                .errorSummary(rs.getString("errorSummary"))
                .orphanedRoutes(rs.getString("orphanedRoutes"))
                .manifest(rs.getString("manifest"))
                .startedAt(instant(rs, "startedAt"))
                .completedAt(instant(rs, "completedAt"))
                .createdAt(instant(rs, "createdAt"))
                .updatedAt(instant(rs, "updatedAt"))
                .build();
    }

    private StaticGenerationPageResult mapResult(ResultSet rs, int rowNum) throws SQLException {
        return StaticGenerationPageResult.builder()
                .id(rs.getObject("id", UUID.class))
                .jobId(rs.getObject("jobId", UUID.class))
                .pageId(rs.getObject("pageId", UUID.class))
                .slug(rs.getString("slug"))
                .pageUrl(rs.getString("pageUrl"))
                .status(StaticGenerationPageStatus.parse(rs.getString("status")))
                .errorDetails(rs.getString("errorDetails"))
                .generatedAt(instant(rs, "generatedAt"))
                .createdAt(instant(rs, "createdAt"))
                .build();
    }

    private MapSqlParameterSource parameters(StaticGenerationJob job) {
        return new MapSqlParameterSource()
                .addValue("id", job.getId())
                .addValue("status", job.getStatus().name())
                .addValue("requestedBy", job.getRequestedBy())
                .addValue("requestedByIdentifier", job.getRequestedByIdentifier())
                .addValue("totalPages", job.getTotalPages())
                .addValue("completedPages", job.getCompletedPages())
                .addValue("failedPages", job.getFailedPages())
                .addValue("currentPage", job.getCurrentPage())
                .addValue("errorSummary", job.getErrorSummary())
                .addValue("orphanedRoutes", job.getOrphanedRoutes())
                .addValue("manifest", job.getManifest())
                .addValue("startedAt", timestamp(job.getStartedAt()))
                .addValue("completedAt", timestamp(job.getCompletedAt()))
                .addValue("createdAt", timestamp(job.getCreatedAt()))
                .addValue("updatedAt", timestamp(job.getUpdatedAt()));
    }

    private NamedParameterJdbcTemplate jdbc() {
        return dataSourceManager.get(DATASOURCE).getNamedParameterJdbcTemplate();
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }
}
