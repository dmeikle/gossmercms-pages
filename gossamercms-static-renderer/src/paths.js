import path from 'node:path';

const SLUG = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;
const RESERVED = new Set(['static', 'assets', '.gossamer-static', '.well-known']);

export function isHomepage(slug) {
    const value = String(slug || '').trim();
    return value === '/' || value === 'home';
}

export function assertSlug(slug) {
    const value = String(slug || '').trim();
    if (!value || value.includes('..') || value.includes('\\') || value.includes('%')) {
        throw new Error('Invalid page slug');
    }
    if (value === '/') return;
    if (value.includes('/') || !SLUG.test(value)) {
        throw new Error('Invalid page slug');
    }
}

export function routePath(slug) {
    assertSlug(slug);
    return isHomepage(slug) ? '/' : `/${String(slug).trim()}`;
}

export function destinationForSlug(publicRoot, slug) {
    assertSlug(slug);
    const root = path.resolve(publicRoot);
    const relative = isHomepage(slug)
        ? 'index.html'
        : path.join(String(slug).trim(), 'index.html');
    const destination = path.resolve(root, relative);
    const relativeToRoot = path.relative(root, destination);
    if (relativeToRoot.startsWith('..') || path.isAbsolute(relativeToRoot)) {
        throw new Error('Page path escapes the public root');
    }
    return destination;
}

export function isReservedRoute(name) {
    return RESERVED.has(name);
}

export { SLUG };
