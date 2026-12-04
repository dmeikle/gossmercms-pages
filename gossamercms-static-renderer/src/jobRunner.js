import fs from 'node:fs';
import path from 'node:path';
import { createRenderApp } from './renderServer.js';
import { destinationForSlug, routePath } from './paths.js';
import { orphanedRoutes, writePublishedRoutes } from './reconcile.js';
import { writeAtomic } from './writeAtomic.js';

export function createJobRunner({
    config,
    cms,
    renderPage,
    launchBrowser,
    listen = defaultListen,
}) {
    let activeJobId = null;

    async function run(jobId) {
        const shellPath = path.join(config.publicRoot, 'app-shell.html');
        let server;
        let browser;
        try {
            if (!fs.existsSync(shellPath)) {
                throw new Error('The clean application shell is missing. Deploy app-shell.html before regenerating pages.');
            }
            const manifest = await cms.manifest(jobId);
            const pages = manifest.pages || [];
            server = await listen(createRenderApp({
                publicRoot: config.publicRoot,
                shellPath,
                cmsApiUrl: config.cmsApiUrl,
            }));
            browser = await launchBrowser(config);
            await mapPool(pages, config.renderConcurrency, async (page) => {
                const route = page.path || routePath(page.slug);
                await cms.heartbeat(jobId, page.slug);
                try {
                    const html = await retry(() => renderPage(browser, {
                        url: `${server.baseUrl}${route}`,
                        timeoutMs: config.pageTimeoutMs,
                        expected: page,
                    }));
                    writeAtomic(destinationForSlug(config.publicRoot, page.slug), html);
                    await cms.result(jobId, {
                        pageId: page.pageId,
                        slug: page.slug,
                        status: 'SUCCEEDED',
                        generatedAt: new Date().toISOString(),
                    });
                } catch (error) {
                    await cms.result(jobId, {
                        pageId: page.pageId,
                        slug: page.slug,
                        status: 'FAILED',
                        errorDetails: error.message,
                        generatedAt: new Date().toISOString(),
                    });
                }
            });
            const orphans = orphanedRoutes(config.publicRoot, pages);
            try {
                writePublishedRoutes(config.publicRoot, pages);
            } catch (error) {
                console.error('Could not record the published route set:', error.message);
            }
            await cms.complete(jobId, { orphanedRoutes: orphans });
        } catch (error) {
            console.error(`Static generation job ${jobId} failed:`, error.message);
            await cms.complete(jobId, {
                status: 'FAILED',
                errorSummary: error.message,
            }).catch((reportError) => {
                console.error(`Could not report job ${jobId}:`, reportError.message);
            });
        } finally {
            if (browser) await browser.close().catch(() => {});
            if (server) await server.close();
        }
    }

    return {
        activeJobId() {
            return activeJobId;
        },
        start(jobId) {
            if (!config.token) {
                const error = new Error('Static generation token is not configured');
                error.statusCode = 503;
                throw error;
            }
            if (activeJobId) {
                const error = new Error('A generation job is already running');
                error.statusCode = 409;
                throw error;
            }
            activeJobId = jobId;
            setImmediate(() => {
                run(jobId).finally(() => {
                    if (activeJobId === jobId) activeJobId = null;
                });
            });
        },
    };
}

async function mapPool(items, limit, worker) {
    const queue = [...items];
    const size = Math.max(1, Math.min(limit || 1, Math.max(queue.length, 1)));
    await Promise.all(Array.from({ length: size }, async () => {
        while (queue.length) {
            const item = queue.shift();
            await worker(item);
        }
    }));
}

async function retry(operation) {
    try {
        return await operation();
    } catch (error) {
        if (error.permanent !== false) throw error;
        return operation();
    }
}

function defaultListen(app) {
    return new Promise((resolve, reject) => {
        const server = app.listen(0, '127.0.0.1', () => {
            const address = server.address();
            resolve({
                baseUrl: `http://127.0.0.1:${address.port}`,
                close: () => new Promise((done) => server.close(done)),
            });
        });
        server.on('error', reject);
    });
}
