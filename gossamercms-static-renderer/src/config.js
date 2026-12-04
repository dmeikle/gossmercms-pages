export function readConfig(env = process.env) {
    const number = (name, fallback) => {
        const value = Number(env[name]);
        return Number.isFinite(value) && value > 0 ? value : fallback;
    };
    return {
        port: number('PORT', 8095),
        publicRoot: env.PUBLIC_ROOT || '/app/public',
        cmsApiUrl: (env.CMS_API_URL || 'http://gossamer-quantum:8080/api1.0').replace(/\/+$/, ''),
        callbackBaseUrl: (env.CALLBACK_BASE_URL || env.CMS_API_URL || 'http://gossamer-quantum:8080/api1.0').replace(/\/+$/, ''),
        publicOrigin: (env.PUBLIC_ORIGIN || 'https://quantumunit.com').replace(/\/+$/, ''),
        token: env.STATIC_GENERATION_TOKEN || '',
        renderConcurrency: number('RENDER_CONCURRENCY', 1),
        pageTimeoutMs: number('PAGE_TIMEOUT_MS', 45000),
        jobTimeoutMs: number('JOB_TIMEOUT_MS', 20 * 60 * 1000),
        executablePath: env.PUPPETEER_EXECUTABLE_PATH || '',
        noSandbox: env.CHROMIUM_NO_SANDBOX !== 'false',
    };
}
