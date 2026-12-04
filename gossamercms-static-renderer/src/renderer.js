import { normalizeHtml, validateCaptured } from './validateHtml.js';

export async function renderPage(browser, { url, timeoutMs = 45000, expected = {} }) {
    const page = await browser.newPage();
    const failedApi = [];
    const consoleErrors = [];
    page.setDefaultNavigationTimeout(timeoutMs);
    page.on('console', (message) => {
        if (message.type() === 'error') consoleErrors.push(message.text().slice(0, 300));
    });
    page.on('pageerror', (error) => consoleErrors.push(String(error.message || error).slice(0, 300)));
    page.on('requestfailed', (request) => {
        if (request.url().includes('/api1.0/')) {
            failedApi.push(`${request.url()} ${request.failure()?.errorText || ''}`.slice(0, 300));
        }
    });
    page.on('response', (response) => {
        if (response.status() >= 400 && response.url().includes('/api1.0/')) {
            failedApi.push(`${response.status()} ${response.url()}`.slice(0, 300));
        }
    });
    try {
        await page.goto(url, { waitUntil: 'domcontentloaded', timeout: timeoutMs });
        await page.waitForFunction(() => {
            const root = document.querySelector('#root');
            if (!root) return false;
            return root.querySelector('.cms-section') || root.querySelector('[role="alert"]');
        }, { timeout: timeoutMs });
        await scrollPage(page);
        await page.evaluate(() => (document.fonts ? document.fonts.ready : null));
        const captured = await page.evaluate(() => ({
            html: document.documentElement.outerHTML,
            title: document.title,
            canonical: document.querySelector('link[rel="canonical"]')?.href || '',
            description: document.querySelector('meta[name="description"]')?.content || '',
            lang: document.documentElement.lang || '',
            sections: document.querySelectorAll('#root .cms-section').length,
            text: document.querySelector('#root')?.innerText || '',
            hasHeader: Boolean(document.querySelector('header')),
            hasFooter: Boolean(document.querySelector('footer')),
            alert: document.querySelector('#root [role="alert"]')?.innerText || '',
        }));
        captured.failedApi = failedApi;
        captured.consoleErrors = consoleErrors;
        const validation = validateCaptured(captured, expected);
        if (!validation.ok) {
            const error = new Error(validation.reason);
            error.permanent = !/timed out|CMS API request failed/i.test(validation.reason);
            throw error;
        }
        return normalizeHtml(captured.html);
    } catch (error) {
        if (/timeout|timed out|net::/i.test(error.message || '')) error.permanent = false;
        throw error;
    } finally {
        await page.close();
    }
}

async function scrollPage(page) {
    await page.evaluate(async () => {
        const step = Math.max(window.innerHeight, 500);
        const height = document.body.scrollHeight;
        for (let position = 0; position < height; position += step) {
            window.scrollTo(0, position);
            await new Promise((resolve) => setTimeout(resolve, 150));
        }
        window.scrollTo(0, 0);
    });
}
