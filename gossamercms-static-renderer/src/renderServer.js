import express from 'express';
import fs from 'node:fs';
import path from 'node:path';

export function createRenderApp({ publicRoot, shellPath, cmsApiUrl }) {
    const app = express();
    const root = path.resolve(publicRoot);
    const shell = path.resolve(shellPath);
    const apiBase = cmsApiUrl.replace(/\/+$/, '');

    app.use('/api1.0', async (request, response) => {
        if (!['GET', 'HEAD'].includes(request.method)) {
            response.status(405).json({ message: 'Method not allowed' });
            return;
        }
        const suffix = request.originalUrl.replace(/^\/api1\.0\/?/, '');
        if (!isSafeApiSuffix(suffix)) {
            response.status(400).json({ message: 'Rejected API path' });
            return;
        }
        try {
            const upstream = await fetch(`${apiBase}/${suffix}`, {
                method: request.method,
                headers: { accept: request.get('accept') || 'application/json' },
            });
            response.status(upstream.status);
            const contentType = upstream.headers.get('content-type');
            if (contentType) response.set('Content-Type', contentType);
            if (request.method === 'HEAD') {
                response.end();
                return;
            }
            response.end(Buffer.from(await upstream.arrayBuffer()));
        } catch (error) {
            response.status(502).json({ message: 'Unable to reach CMS API' });
        }
    });

    app.use(express.static(root, { index: false, fallthrough: true }));

    app.use((request, response, next) => {
        if (!['GET', 'HEAD'].includes(request.method) || path.extname(request.path)) {
            next();
            return;
        }
        if (!fs.existsSync(shell)) {
            response.status(503).type('text/plain').send('Application shell is not available');
            return;
        }
        response.sendFile(shell);
    });

    return app;
}

export function isSafeApiSuffix(suffix) {
    if (!suffix || suffix.includes('\\') || suffix.includes('@') || suffix.includes('://')) return false;
    let decoded = suffix;
    try {
        decoded = decodeURIComponent(suffix);
    } catch {
        return false;
    }
    if (decoded.includes('..') || decoded.includes('\\') || decoded.includes('@') || decoded.includes('://')) return false;
    return /^[A-Za-z0-9/_\-.?=&%:+]*$/.test(suffix);
}
