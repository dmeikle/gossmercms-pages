import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import http from 'node:http';
import { destinationForSlug } from '../src/paths.js';
import { validateCaptured, normalizeHtml } from '../src/validateHtml.js';
import { writeAtomic } from '../src/writeAtomic.js';
import { orphanedRoutes } from '../src/reconcile.js';
import { createRenderApp } from '../src/renderServer.js';
import { createJobRunner } from '../src/jobRunner.js';

const captured = {
    html: '<html lang="en"><head><title>Web Design</title><link rel="canonical" href="https://quantumunit.com/web-design"><meta name="description" content="Design services"></head><body><header></header><div id="root"><section class="cms-section">Visible page</section></div><footer></footer></body></html>',
    title: 'Web Design',
    canonical: 'https://quantumunit.com/web-design',
    description: 'Design services',
    lang: 'en',
    sections: 1,
    text: 'Visible page',
    hasHeader: true,
    hasFooter: true,
    alert: '',
};

test('rejects invalid slugs and path traversal', () => {
    const root = fs.mkdtempSync(path.join(os.tmpdir(), 'static-paths-'));
    assert.equal(path.basename(path.dirname(destinationForSlug(root, 'web-design'))), 'web-design');
    assert.equal(path.basename(destinationForSlug(root, 'home')), 'index.html');
    assert.throws(() => destinationForSlug(root, '../etc/passwd'));
    assert.throws(() => destinationForSlug(root, 'web/../../etc'));
    assert.throws(() => destinationForSlug(root, 'Web Design'));
});

test('rejects an empty shell, a loading page, and the wrong canonical URL', () => {
    assert.equal(validateCaptured(captured, {
        expectedTitle: 'Web Design',
        expectedDescription: 'Design services',
        canonicalUrl: 'https://quantumunit.com/web-design',
    }).ok, true);
    assert.match(validateCaptured({ ...captured, sections: 0, text: '' }).reason, /CMS sections/);
    assert.match(validateCaptured({ ...captured, text: 'Loading page...' }).reason, /loading/i);
    assert.match(validateCaptured(captured, { canonicalUrl: 'https://quantumunit.com/about-us' }).reason, /canonical/);
});

test('fixes the loader stylesheet and preserves the previous file when validation fails', () => {
    const root = fs.mkdtempSync(path.join(os.tmpdir(), 'static-write-'));
    const destination = path.join(root, 'web-design', 'index.html');
    fs.mkdirSync(path.dirname(destination), { recursive: true });
    fs.writeFileSync(destination, 'previous valid page');
    const html = normalizeHtml('<html lang="en"><link rel="stylesheet" href="assets/css/loader.css"></html>');
    assert.match(html, /href="\/assets\/css\/loader.css"/);
    writeAtomic(destination, html);
    assert.equal(fs.readFileSync(destination, 'utf8'), html);
    assert.throws(() => writeAtomic(destination, 'not a document'));
    assert.equal(fs.readFileSync(destination, 'utf8'), html);
});

test('serves the application shell instead of previously generated route HTML and proxies the CMS API', async () => {
    const root = fs.mkdtempSync(path.join(os.tmpdir(), 'static-server-'));
    fs.writeFileSync(path.join(root, 'app-shell.html'), 'CLEAN SHELL');
    fs.mkdirSync(path.join(root, 'web-design'), { recursive: true });
    fs.writeFileSync(path.join(root, 'web-design', 'index.html'), 'STALE PAGE');
    fs.mkdirSync(path.join(root, 'static'), { recursive: true });
    fs.writeFileSync(path.join(root, 'static', 'app.js'), 'asset');
    const cms = http.createServer((request, response) => {
        response.setHeader('content-type', 'application/json');
        response.end(JSON.stringify({ path: request.url }));
    });
    await new Promise((resolve) => cms.listen(0, '127.0.0.1', resolve));
    const app = createRenderApp({
        publicRoot: root,
        shellPath: path.join(root, 'app-shell.html'),
        cmsApiUrl: `http://127.0.0.1:${cms.address().port}/api1.0`,
    });
    const server = await new Promise((resolve) => {
        const listener = app.listen(0, '127.0.0.1', () => resolve(listener));
    });
    const base = `http://127.0.0.1:${server.address().port}`;
    try {
        assert.equal(await (await fetch(`${base}/web-design`)).text(), 'CLEAN SHELL');
        assert.equal(await (await fetch(`${base}/`)).text(), 'CLEAN SHELL');
        assert.equal(await (await fetch(`${base}/static/app.js`)).text(), 'asset');
        const proxied = await (await fetch(`${base}/api1.0/cms/pages/slug/home`)).json();
        assert.equal(proxied.path, '/api1.0/cms/pages/slug/home');
        assert.equal((await fetch(`${base}/api1.0/%2e%2e%2fsecret`)).status, 400);
    } finally {
        await new Promise((resolve) => server.close(resolve));
        await new Promise((resolve) => cms.close(resolve));
    }
});

test('continues after page failures, preserves files, and rejects a second job', async () => {
    const root = fs.mkdtempSync(path.join(os.tmpdir(), 'static-job-'));
    fs.writeFileSync(path.join(root, 'app-shell.html'), '<html>shell</html>');
    fs.mkdirSync(path.join(root, 'old-page'), { recursive: true });
    fs.writeFileSync(path.join(root, 'old-page', 'index.html'), 'keep me');
    fs.writeFileSync(path.join(root, 'index.html'), 'previous home');
    const calls = [];
    const cms = {
        async manifest() {
            return {
                pages: [
                    page('home', '/'),
                    page('web-design', '/web-design'),
                    page('about-us', '/about-us'),
                ],
            };
        },
        async heartbeat(jobId, slug) { calls.push(['heartbeat', slug]); },
        async result(jobId, result) { calls.push(['result', result.slug, result.status]); },
        async complete(jobId, payload) { calls.push(['complete', payload.status || 'OK', payload.orphanedRoutes]); },
    };
    const runner = createJobRunner({
        config: {
            publicRoot: root,
            cmsApiUrl: 'http://cms.test/api1.0',
            token: 'token',
            renderConcurrency: 1,
            pageTimeoutMs: 1000,
        },
        cms,
        listen: async () => ({ baseUrl: 'http://renderer.test', close: async () => {} }),
        launchBrowser: async () => ({ close: async () => {} }),
        renderPage: async (_browser, { url }) => {
            if (url.endsWith('/web-design')) throw Object.assign(new Error('CMS content missing'), { permanent: true });
            if (url.endsWith('/about-us')) {
                const error = new Error('Navigation timeout');
                error.permanent = false;
                throw error;
            }
            return '<html lang="en"><body><header></header><footer></footer><div id="root"><section class="cms-section">Home</section></div></body></html>';
        },
    });
    runner.start('job-1');
    assert.throws(() => runner.start('job-2'), /already running/);
    await waitFor(() => calls.some((call) => call[0] === 'complete'));
    assert.deepEqual(calls.filter((call) => call[0] === 'result').map((call) => call[2]), ['SUCCEEDED', 'FAILED', 'FAILED']);
    assert.equal(fs.readFileSync(path.join(root, 'old-page', 'index.html'), 'utf8'), 'keep me');
    assert.match(fs.readFileSync(path.join(root, 'index.html'), 'utf8'), /cms-section/);
    assert.equal(fs.existsSync(path.join(root, 'web-design', 'index.html')), false);
    const complete = calls.find((call) => call[0] === 'complete');
    assert.deepEqual(complete[2], ['/old-page']);
});

function page(slug, route) {
    return {
        pageId: slug,
        slug,
        path: route,
        expectedTitle: '',
        expectedDescription: '',
        canonicalUrl: `https://quantumunit.com${route === '/' ? '' : route}`,
    };
}

async function waitFor(predicate) {
    const started = Date.now();
    while (!predicate()) {
        if (Date.now() - started > 2000) throw new Error('Timed out waiting for the job');
        await new Promise((resolve) => setTimeout(resolve, 10));
    }
}
