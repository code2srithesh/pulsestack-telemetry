package com.pulsestack.service;

import com.pulsestack.model.Metric;
import com.pulsestack.model.MetricBatchRequest;
import com.pulsestack.repository.MetricRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import jakarta.validation.Valid;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * MetricIngestionService: Core ingestion and persistence logic.
 * 
 * Responsibilities:
 * - Validate incoming metric batches
 * - Parse ISO timestamps
 * - Persist metrics efficiently to PostgreSQL
 * - Handle errors gracefully
 * 
 * Design: Accepts batches to amortize overhead over multiple metrics.
 * Validation happens before persistence to catch malformed data early.
 */
@Service
public class MetricIngestionService {

    private static final Logger logger = LoggerFactory.getLogger(MetricIngestionService.class);
    private static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    @Autowired
    private MetricRepository metricRepository;

    /**
     * Ingest a batch of metrics from an agent.
     * 
     * Returns true on success, logs errors but doesn't throw.
     * This allows agents to retry on failure without crashing.
     */
    public boolean ingestBatch(@Valid MetricBatchRequest batchRequest) {
        if (batchRequest == null || batchRequest.getMetrics() == null ||
                batchRequest.getMetrics().isEmpty()) {
            logger.warn("Received empty metric batch");
            return true; // Not an error, just nothing to do
        }

        List<Metric> validMetrics = new ArrayList<>();
        int skippedCount = 0;

        // Validate and transform each snapshot
        for (MetricBatchRequest.MetricSnapshot snapshot : batchRequest.getMetrics()) {
            try {
                Metric metric = parseAndValidateSnapshot(snapshot);
                if (metric != null) {
                    validMetrics.add(metric);
                } else {
                    skippedCount++;
                }
            } catch (Exception e) {
                logger.warn("Failed to parse metric snapshot: {}", e.getMessage());
                skippedCount++;
            }
        }

        // Persist all valid metrics
        try {
            if (!validMetrics.isEmpty()) {
                metricRepository.saveAll(validMetrics);
                logger.info("Ingested {} metrics ({} skipped)", validMetrics.size(), skippedCount);
            }
            return true;
        } catch (Exception e) {
            logger.error("Database error during metric persistence: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * Parse and validate a single metric snapshot from agent JSON.
     * 
     * Returns null if validation fails; logs warnings for diagnostics.
     * Strict parsing to catch malformed agent submissions early.
     */
    private Metric parseAndValidateSnapshot(MetricBatchRequest.MetricSnapshot snapshot) {
        if (snapshot == null) {
            return null;
        }

        // Validate service_id
        if (snapshot.getService_id() == null || snapshot.getService_id().trim().isEmpty()) {
            logger.warn("Metric missing service_id");
            return null;
        }

        // Validate timestamp
        ZonedDateTime measuredAt;
        try {
            measuredAt = ZonedDateTime.parse(snapshot.getTimestamp(), ISO_FORMATTER);
        } catch (Exception e) {
            logger.warn("Invalid timestamp format: {}", snapshot.getTimestamp());
            return null;
        }

        // Validate CPU percent
        if (snapshot.getCpu_percent() == null ||
                snapshot.getCpu_percent() < 0 || snapshot.getCpu_percent() > 100) {
            logger.warn("Invalid CPU percent: {}", snapshot.getCpu_percent());
            return null;
        }

        // Validate memory percent
        if (snapshot.getMemory_percent() == null ||
                snapshot.getMemory_percent() < 0 || snapshot.getMemory_percent() > 100) {
            logger.warn("Invalid memory percent: {}", snapshot.getMemory_percent());
            return null;
        }

        // All validations passed
        return new Metric(
                snapshot.getService_id().trim(),
                measuredAt,
                snapshot.getCpu_percent(),
                snapshot.getMemory_percent());
    }

    /**
     * Retrieve metrics for a specific service over a time window.
     * Used by analysis engine to evaluate performance trends.
     */
    public List<Metric> getMetricsForAnalysis(String serviceId,
            ZonedDateTime startTime,
            ZonedDateTime endTime) {
        try {
            return metricRepository.findByServiceIdAndTimeRange(serviceId, startTime, endTime);
        } catch (Exception e) {
            logger.error("Error retrieving metrics: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * Get all monitored service IDs.
     */
    public List<String> getAllServiceIds() {
        try {
            return metricRepository.findAllServiceIds();
        } catch (Exception e) {
            logger.error("Error retrieving service IDs: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
}
