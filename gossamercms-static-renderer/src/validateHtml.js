export function validateCaptured(captured, expected = {}) {
    const text = String(captured?.text || '').trim();
    const title = String(captured?.title || '').trim();
    const reasons = [];
    if (!captured?.html || !captured.html.includes('<html')) {
        reasons.push('The document is not a complete HTML page');
    }
    if (!captured?.sections) {
        reasons.push('The page has no rendered CMS sections');
    }
    if (!text || /loading page/i.test(text)) {
        reasons.push('The page is still the loading shell');
    }
    if (captured?.alert && !captured.sections) {
        reasons.push(captured.alert || 'The page rendered an error state');
    }
    if (!captured?.hasHeader || !captured?.hasFooter) {
        reasons.push('The page header or footer was not rendered');
    }
    if (!captured?.lang) {
        reasons.push('The document has no language');
    }
    if (expected.expectedTitle && title !== expected.expectedTitle) {
        reasons.push(`The page title is "${title}" instead of "${expected.expectedTitle}"`);
    }
    if (expected.canonicalUrl && normalizeUrl(captured.canonical) !== normalizeUrl(expected.canonicalUrl)) {
        reasons.push(`The canonical URL is "${captured.canonical || ''}" instead of "${expected.canonicalUrl}"`);
    }
    if (expected.expectedDescription) {
        const description = String(captured.description || '').trim();
        if (description !== expected.expectedDescription) {
            reasons.push('The meta description does not match the CMS page');
        }
    }
    if (captured?.failedApi?.length) {
        reasons.push(`CMS API request failed: ${captured.failedApi[0]}`);
    }
    return {
        ok: reasons.length === 0,
        reason: reasons[0] || '',
        reasons,
    };
}

export function normalizeHtml(html) {
    const document = String(html || '').replace(
        /href=(["'])assets\/css\/loader\.css\1/g,
        'href=$1/assets/css/loader.css$1'
    );
    if (/^<!doctype html>/i.test(document)) return document;
    return `<!doctype html>\n${document}`;
}

function normalizeUrl(value) {
    return String(value || '').replace(/\/+$/, '');
}
