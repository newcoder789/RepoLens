package com.example.backend.config;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

@Configuration
@EnableAsync
public class AppConfig {
    @Bean
    RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Bean(name = "indexingExecutor")
    Executor indexingExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("index-");
        executor.initialize();
        return executor;
    }
}

/*
 * If you ran that on the normal HTTP thread, POST /api/repos/{id}/index would
 * block and time out.
 * 
 * Instead:
 * 
 * @EnableAsync enables Spring's background execution (@Async).
 * indexingExecutor (AppConfig.java) creates a dedicated thread pool so indexing
 * doesn't starve your web server or other background tasks:
        * corePoolSize(2) / maxPoolSize(4) → runs 2–4 repo indexing jobs in parallel.
        * queueCapacity(50) → queues up to 50 extra jobs if all 4 threads are busy.
        * threadNamePrefix("index-") → names threads index-1, index-2, etc. in your
        logs.
 * In IndexingService.java, @Async("indexingExecutor") runs indexAsync(...) on
 * that pool immediately after startIndexing(...) returns 202 Accepted, while
 * the frontend polls /api/repos/{id}/status for live filesProcessed /
 * filesTotal progress.
 */