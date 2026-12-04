import fs from 'node:fs';
import path from 'node:path';
import { createRenderApp } from './renderServer.js';
import { renderPage } from './renderer.js';
import { destinationForSlug, routePath } from './paths.js';
import { writeAtomic } from './writeAtomic.js';

export async function prerenderBuild({ buildDir, sitemapPath, apiBase, launchBrowser }) {
    const indexPath = path.join(buildDir, 'index.html');
    if (!fs.existsSync(indexPath)) throw new Error(`Build index not found: ${indexPath}`);
    const shellPath = path.join(buildDir, 'app-shell.html');
    fs.copyFileSync(indexPath, shellPath);
    const routes = routesFromSitemap(sitemapPath);
    const app = createRenderApp({ publicRoot: buildDir, shellPath, cmsApiUrl: apiBase });
    const server = await new Promise((resolve, reject) => {
        const listener = app.listen(0, '127.0.0.1', () => resolve(listener));
        listener.on('error', reject);
    });
    const baseUrl = `http://127.0.0.1:${server.address().port}`;
    const browser = await launchBrowser();
    try {
        for (const route of routes) {
            const slug = route === '/' ? 'home' : route.replace(/^\//, '');
            const html = await renderPage(browser, { url: `${baseUrl}${routePath(slug)}` });
            writeAtomic(destinationForSlug(buildDir, slug), html);
            console.log(`Saved ${route}`);
        }
    } finally {
        await browser.close();
        await new Promise((resolve) => server.close(resolve));
    }
}

function routesFromSitemap(sitemapPath) {
    const sitemap = fs.readFileSync(sitemapPath, 'utf8');
    const routes = [...new Set([...sitemap.matchAll(/<loc>([^<]+)<\/loc>/g)].map((match) => {
        const pathname = decodeURIComponent(new URL(match[1].trim()).pathname).replace(/\/+$/, '');
        return pathname || '/';
    }))];
    if (!routes.length) throw new Error('No routes found in sitemap.');
    return routes;
}
