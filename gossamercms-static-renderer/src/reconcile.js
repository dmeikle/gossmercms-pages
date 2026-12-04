import fs from 'node:fs';
import path from 'node:path';
import { isReservedRoute, SLUG } from './paths.js';

export function orphanedRoutes(publicRoot, pages) {
    const published = new Set(pages.map((page) => page.path || (page.slug === 'home' ? '/' : `/${page.slug}`)));
    const found = [];
    if (!fs.existsSync(publicRoot)) return found;
    for (const entry of fs.readdirSync(publicRoot, { withFileTypes: true })) {
        if (!entry.isDirectory() || isReservedRoute(entry.name) || !SLUG.test(entry.name)) continue;
        const index = path.join(publicRoot, entry.name, 'index.html');
        const route = `/${entry.name}`;
        if (fs.existsSync(index) && !published.has(route)) found.push(route);
    }
    const homeIndex = path.join(publicRoot, 'index.html');
    if (fs.existsSync(homeIndex) && !published.has('/')) found.push('/');
    return found.sort();
}

export function writePublishedRoutes(publicRoot, pages) {
    const directory = path.join(publicRoot, '.gossamer-static');
    fs.mkdirSync(directory, { recursive: true });
    const file = path.join(directory, 'published-routes.json');
    const temporary = `${file}.${process.pid}.tmp`;
    fs.writeFileSync(temporary, JSON.stringify({
        generatedAt: new Date().toISOString(),
        routes: pages.map((page) => page.path),
    }, null, 2));
    fs.renameSync(temporary, file);
}
