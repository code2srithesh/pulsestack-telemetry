package com.pulsestack.controller;

import com.pulsestack.model.MetricBatchRequest;
import com.pulsestack.service.MetricIngestionService;
import com.pulsestack.service.BottleneckAnalysisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

/**
 * MetricsController: REST API for metric ingestion and analysis.
 * 
 * Exposes endpoints for:
 * - Agents to submit metric batches (write-optimized)
 * - Queries for service list and analysis
 * - Bottleneck reports
 */
@RestController
@RequestMapping("/api/metrics")
public class MetricsController {

    @Autowired
    private MetricIngestionService ingestionService;

    @Autowired
    private BottleneckAnalysisService analysisService;

    /**
     * POST /api/metrics/ingest
     * 
     * Ingestion endpoint optimized for high-frequency writes.
     * Accepts batches of metrics from collection agents.
     * 
     * Expected JSON:
     * {
     * "metrics": [
     * {
     * "timestamp": "2026-02-09T10:30:45.123Z",
     * "service_id": "api-service-1",
     * "cpu_percent": 45.5,
     * "memory_percent": 62.3
     * }
     * ]
     * }
     */
    @PostMapping("/ingest")
    public ResponseEntity<Map<String, String>> ingestMetrics(
            @Valid @RequestBody MetricBatchRequest batchRequest) {

        boolean success = ingestionService.ingestBatch(batchRequest);

        Map<String, String> response = new HashMap<>();
        if (success) {
            response.put("status", "accepted");
            response.put("message", "Metrics queued for persistence");
            return ResponseEntity.ok(response);
        } else {
            response.put("status", "error");
            response.put("message", "Failed to persist metrics; check service logs");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    /**
     * GET /api/metrics/services
     * 
     * Returns list of all monitored service IDs.
     */
    @GetMapping("/services")
    public ResponseEntity<Map<String, Object>> getServices() {
        List<String> services = ingestionService.getAllServiceIds();

        Map<String, Object> response = new HashMap<>();
        response.put("services", services);
        response.put("count", services.size());

        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/metrics/analyze/{serviceId}
     * 
     * Analyze a service for performance bottlenecks.
     * Query parameters:
     * - hours: Number of hours to look back (default 1)
     * 
     * Example: /api/metrics/analyze/api-service-1?hours=2
     */
    @GetMapping("/analyze/{serviceId}")
    public ResponseEntity<Map<String, Object>> analyzeBottlenecks(
            @PathVariable String serviceId,
            @RequestParam(defaultValue = "1") int hours) {

        if (hours < 1 || hours > 168) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", "hours must be between 1 and 168"));
        }

        ZonedDateTime endTime = ZonedDateTime.now();
        ZonedDateTime startTime = endTime.minusHours(hours);

        BottleneckAnalysisService.BottleneckReport report = analysisService.analyzeService(serviceId, startTime,
                endTime);

        Map<String, Object> response = new HashMap<>();
        response.put("service_id", report.getServiceId());
        response.put("analysis_window_hours", hours);
        response.put("start_time", report.getStartTime());
        response.put("end_time", report.getEndTime());
        response.put("insights", report.getInsights());
        response.put("summary", report.toHumanReadable());

        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/metrics/health
     * 
     * Simple health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "healthy");
        response.put("service", "PulseStack Telemetry");
        return ResponseEntity.ok(response);
    }
}
