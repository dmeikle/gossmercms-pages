package com.gossamercms.cms.staticgen;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Data
@ConfigurationProperties(prefix = "gossamercms.static-generation")
public class StaticGenerationProperties {
    private boolean enabled = true;
    private String workerBaseUrl = "http://127.0.0.1:8095";
    private String internalToken = "";
    private String publicOrigin = "https://quantumunit.com";
    private Duration dispatchTimeout = Duration.ofSeconds(15);
    private Duration staleAfter = Duration.ofMinutes(45);
}
