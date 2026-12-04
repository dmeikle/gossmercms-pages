package com.gossamercms.cms.services;

import com.gossamercms.mvc.annotations.ModuleService;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.BadSqlGrammarException;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@ModuleService
public class StaticGenerationMaintenance {
    private static final Logger log = LoggerFactory.getLogger(StaticGenerationMaintenance.class);
    private final StaticPageGenerationService generationService;
    private final ObjectProvider<Flyway> flyway;
    private final AtomicBoolean reconciled = new AtomicBoolean(false);
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "static-generation-maintenance");
        thread.setDaemon(true);
        return thread;
    });

    public StaticGenerationMaintenance(
            StaticPageGenerationService generationService,
            ObjectProvider<Flyway> flyway
    ) {
        this.generationService = generationService;
        this.flyway = flyway;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.LOWEST_PRECEDENCE)
    public void onReady() {
        flyway.ifAvailable(Flyway::migrate);
        reconcileInterruptedJobs();
        scheduler.scheduleWithFixedDelay(this::tick, 1, 1, TimeUnit.MINUTES);
    }

    private void tick() {
        if (!reconciled.get()) {
            reconcileInterruptedJobs();
        }
        if (reconciled.get()) {
            try {
                generationService.failStaleJobs();
            } catch (RuntimeException ex) {
                log.warn("Could not check for stale static generation jobs", ex);
            }
        }
    }

    private void reconcileInterruptedJobs() {
        try {
            generationService.markInterruptedJobs();
            reconciled.set(true);
        } catch (BadSqlGrammarException ex) {
            log.warn("Static generation tables are not available yet; the interrupted-job check will retry");
        }
    }
}
