export function createCmsClient({ callbackBaseUrl, token, fetchImpl = fetch }) {
    const base = callbackBaseUrl.replace(/\/+$/, '');
    async function request(pathname, options = {}) {
        let lastError;
        for (let attempt = 1; attempt <= 3; attempt += 1) {
            try {
                const response = await fetchImpl(`${base}${pathname}`, {
                    ...options,
                    headers: {
                        accept: 'application/json',
                        authorization: `Bearer ${token}`,
                        ...(options.body ? { 'content-type': 'application/json' } : {}),
                        ...(options.headers || {}),
                    },
                });
                if (response.status >= 500 && attempt < 3) {
                    lastError = new Error(`CMS status ${response.status}`);
                    continue;
                }
                const body = await response.json().catch(() => ({}));
                if (!response.ok) {
                    const error = new Error(body.message || `CMS status ${response.status}`);
                    error.status = response.status;
                    throw error;
                }
                return body.data ?? body;
            } catch (error) {
                lastError = error;
                if (error.status && error.status < 500) throw error;
                if (attempt === 3) throw error;
            }
        }
        throw lastError;
    }

    return {
        manifest(jobId) {
            return request(`/internal/cms/static-pages/jobs/${jobId}/manifest`);
        },
        heartbeat(jobId, currentPage) {
            return request(`/internal/cms/static-pages/jobs/${jobId}/heartbeat`, {
                method: 'POST',
                body: JSON.stringify({ currentPage }),
            });
        },
        result(jobId, pageResult) {
            return request(`/internal/cms/static-pages/jobs/${jobId}/results`, {
                method: 'POST',
                body: JSON.stringify(pageResult),
            });
        },
        complete(jobId, payload) {
            return request(`/internal/cms/static-pages/jobs/${jobId}/complete`, {
                method: 'POST',
                body: JSON.stringify(payload || {}),
            });
        },
    };
}
