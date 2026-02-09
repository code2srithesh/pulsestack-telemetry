package com.pulsestack;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * PulseStack Telemetry Service entry point.
 * 
 * Handles high-frequency metric ingestion from distributed agents,
 * stores metrics durably, and provides analysis of performance bottlenecks.
 */
@SpringBootApplication
@EnableScheduling
public class PulseStackApplication {

    public static void main(String[] args) {
        SpringApplication.run(PulseStackApplication.class, args);
    }
}
