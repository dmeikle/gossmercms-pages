CREATE TABLE IF NOT EXISTS cms_static_generation_jobs (
    id UUID PRIMARY KEY,
    status VARCHAR(40) NOT NULL,
    "requestedBy" UUID,
    "requestedByIdentifier" VARCHAR(255),
    "totalPages" INTEGER NOT NULL DEFAULT 0,
    "completedPages" INTEGER NOT NULL DEFAULT 0,
    "failedPages" INTEGER NOT NULL DEFAULT 0,
    "currentPage" VARCHAR(255),
    "errorSummary" TEXT,
    "orphanedRoutes" TEXT,
    manifest TEXT,
    "startedAt" TIMESTAMPTZ,
    "completedAt" TIMESTAMPTZ,
    "createdAt" TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS cms_static_generation_one_active
    ON cms_static_generation_jobs ((TRUE))
    WHERE status IN ('QUEUED', 'RUNNING');

CREATE INDEX IF NOT EXISTS cms_static_generation_jobs_created_idx
    ON cms_static_generation_jobs ("createdAt" DESC);

CREATE TABLE IF NOT EXISTS cms_static_generation_results (
    id UUID PRIMARY KEY,
    "jobId" UUID NOT NULL REFERENCES cms_static_generation_jobs (id),
    "pageId" UUID,
    slug VARCHAR(255) NOT NULL,
    "pageUrl" VARCHAR(2048),
    status VARCHAR(40) NOT NULL,
    "errorDetails" TEXT,
    "generatedAt" TIMESTAMPTZ,
    "createdAt" TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT cms_static_generation_results_job_slug UNIQUE ("jobId", slug)
);

CREATE INDEX IF NOT EXISTS cms_static_generation_results_job_idx
    ON cms_static_generation_results ("jobId", "createdAt");
