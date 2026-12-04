package com.gossamercms.cms.staticgen;

import com.gossamercms.mvc.annotations.ModuleService;
import com.gossamercms.mvc.exceptions.ApiException;
import org.springframework.http.HttpStatus;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

@ModuleService
public class HttpStaticGenerationWorkerClient implements StaticGenerationWorkerClient {
    private final StaticGenerationProperties properties;
    private final HttpClient httpClient;

    public HttpStaticGenerationWorkerClient(StaticGenerationProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @Override
    public void dispatch(UUID jobId) {
        URI uri = workerUri();
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(properties.getDispatchTimeout() == null
                        ? Duration.ofSeconds(15)
                        : properties.getDispatchTimeout())
                .header("Authorization", "Bearer " + properties.getInternalToken())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"jobId\":\"" + jobId + "\"}"))
                .build();
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception ex) {
            throw new ApiException(
                    "WORKER_UNAVAILABLE",
                    "The rendering worker could not be reached.",
                    HttpStatus.BAD_GATEWAY.value()
            );
        }
        if (response.statusCode() == HttpStatus.CONFLICT.value()) {
            throw new ApiException(
                    "WORKER_BUSY",
                    "The rendering worker is already generating pages.",
                    HttpStatus.CONFLICT.value()
            );
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new ApiException(
                    "WORKER_UNAVAILABLE",
                    "The rendering worker rejected the generation job.",
                    HttpStatus.BAD_GATEWAY.value()
            );
        }
    }

    private URI workerUri() {
        String base = properties.getWorkerBaseUrl() == null ? "" : properties.getWorkerBaseUrl().trim();
        if (base.isEmpty()) {
            throw new ApiException(
                    "STATIC_GENERATION_DISABLED",
                    "Static page generation is not configured.",
                    HttpStatus.SERVICE_UNAVAILABLE.value()
            );
        }
        URI uri;
        try {
            uri = URI.create(base.replaceAll("/+$", "") + "/internal/jobs");
        } catch (IllegalArgumentException ex) {
            throw new ApiException(
                    "STATIC_GENERATION_DISABLED",
                    "Static page generation is not configured.",
                    HttpStatus.SERVICE_UNAVAILABLE.value()
            );
        }
        String scheme = uri.getScheme();
        if (uri.getUserInfo() != null
                || scheme == null
                || !(scheme.equals("http") || scheme.equals("https"))
                || uri.getHost() == null) {
            throw new ApiException(
                    "STATIC_GENERATION_DISABLED",
                    "Static page generation is not configured.",
                    HttpStatus.SERVICE_UNAVAILABLE.value()
            );
        }
        return uri;
    }
}
