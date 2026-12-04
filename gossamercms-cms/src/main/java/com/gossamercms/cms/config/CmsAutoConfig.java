package com.gossamercms.cms.config;

import com.gossamercms.cms.staticgen.StaticGenerationProperties;
import com.gossamercms.mvc.autoconfig.*;
import jakarta.annotation.PostConstruct;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@AutoConfiguration
@EnableConfigurationProperties(StaticGenerationProperties.class)
@EnableModuleModels(basePackage = "com.gossamercms.cms.models")
@EnableModuleConverters(basePackage = "com.gossamercms.cms.converters")
@EnableModuleDbServices(basePackage = "com.gossamercms.cms.data")
@EnableModuleHandlers(basePackage = "com.gossamercms.cms.handlers")
@EnableModuleServices(basePackage = {
        "com.gossamercms.cms.services",
        "com.gossamercms.cms.staticgen"
})
@EnableModuleProviders(basePackage = "com.gossamercms.cms.providers")
@EnableModuleEventListeners(basePackage = "com.gossamercms.cms.listeners")
public class CmsAutoConfig {

    @PostConstruct
    public void init() {
        System.out.println("************************************************************");
        System.out.println(">>> CmsAutoConfig LOADED");
        System.out.println("************************************************************");
    }

}
