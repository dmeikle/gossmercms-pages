import express from 'express';
import { readConfig } from './config.js';
import { createCmsClient } from './cmsClient.js';
import { createJobRunner } from './jobRunner.js';
import { renderPage } from './renderer.js';

const config = readConfig();
const cms = createCmsClient({ callbackBaseUrl: config.callbackBaseUrl, token: config.token });
const jobs = createJobRunner({
    config,
    cms,
    renderPage,
    launchBrowser,
});

const app = express();
app.disable('x-powered-by');
app.use(express.json({ limit: '32kb' }));

app.get('/health', (_request, response) => {
    response.json({ status: 'ok' });
});

app.post('/internal/jobs', (request, response) => {
    if (!authorized(request, config.token)) {
        response.status(401).json({ message: 'Unauthorized' });
        return;
    }
    const jobId = request.body?.jobId;
    if (!/^[0-9a-f-]{36}$/i.test(jobId || '')) {
        response.status(400).json({ message: 'A job id is required' });
        return;
    }
    try {
        jobs.start(jobId);
        response.status(202).json({ jobId, status: 'RUNNING' });
    } catch (error) {
        response.status(error.statusCode || 500).json({ message: error.message });
    }
});

const server = app.listen(config.port, '0.0.0.0', () => {
    console.log(`Static renderer listening on ${config.port}`);
});

for (const signal of ['SIGTERM', 'SIGINT']) {
    process.on(signal, () => {
        server.close(() => process.exit(0));
        setTimeout(() => process.exit(0), 10000).unref();
    });
}

function authorized(request, token) {
    if (!token) return false;
    const header = request.get('authorization') || '';
    const presented = header.replace(/^Bearer\s+/i, '');
    return presented.length === token.length && presented === token;
}

async function launchBrowser(browserConfig) {
    const puppeteer = (await import('puppeteer')).default;
    return puppeteer.launch({
        headless: true,
        executablePath: browserConfig.executablePath || undefined,
        args: [
            '--disable-dev-shm-usage',
            '--disable-gpu',
            ...(browserConfig.noSandbox ? ['--no-sandbox', '--disable-setuid-sandbox'] : []),
        ],
    });
}
