package com.financialpipeline;

import com.financialpipeline.engine.ProcessingEngine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Main Spring Boot application for Financial Data Pipeline
 */
@Slf4j
@SpringBootApplication
public class FinancialDataPipelineApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinancialDataPipelineApplication.class, args);
    }

    /**
     * Initialize processing engine on application startup
     */
    @Bean
    public CommandLineRunner initializeEngine(ProcessingEngine processingEngine) {
        return args -> {
            log.info("Initializing Financial Data Pipeline");
            processingEngine.start();
            log.info("Processing engine started successfully");
        };
    }
}
