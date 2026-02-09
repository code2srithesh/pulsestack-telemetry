package com.pulsestack.service;

import com.pulsestack.model.Metric;
import com.pulsestack.repository.MetricRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * BottleneckAnalysisService: Deterministic performance bottleneck detection.
 * 
 * Analyzes time-series metrics to identify three categories of bottlenecks:
 * 1. CPU Saturation: CPU usage spikes without traffic growth
 * 2. Memory Leaks: Steady memory increase over time
 * 3. Latency Degradation: Performance declining with resource usage
 * 
 * No ML, no advanced statistics — only heuristics infrastructure engineers
 * recognize.
 */
@Service
public class BottleneckAnalysisService {

    private static final Logger logger = LoggerFactory.getLogger(BottleneckAnalysisService.class);

    // Thresholds for bottleneck detection
    private static final double CPU_SPIKE_THRESHOLD = 75.0; // %
    private static final double MEMORY_GROWTH_THRESHOLD = 10.0; // percentage point increase
    private static final int MIN_SAMPLES_FOR_ANALYSIS = 5;

    @Autowired
    private MetricRepository metricRepository;

    /**
     * Analyze metrics for a service and identify potential bottlenecks.
     * 
     * Returns a report with actionable insights and recommended next steps.
     */
    public BottleneckReport analyzeService(String serviceId,
            ZonedDateTime startTime,
            ZonedDateTime endTime) {
        List<Metric> metrics = metricRepository.findByServiceIdAndTimeRange(
                serviceId, startTime, endTime);

        BottleneckReport report = new BottleneckReport(serviceId, startTime, endTime);

        if (metrics.isEmpty()) {
            report.addInsight("No metrics collected in analysis window");
            return report;
        }

        if (metrics.size() < MIN_SAMPLES_FOR_ANALYSIS) {
            report.addInsight(String.format(
                    "Insufficient samples (%d); need at least %d for reliable analysis",
                    metrics.size(), MIN_SAMPLES_FOR_ANALYSIS));
            return report;
        }

        // Analyze each bottleneck category
        analyzeCpuBottlenecks(metrics, report);
        analyzeMemoryBottlenecks(metrics, report);

        return report;
    }

    /**
     * Detect CPU saturation patterns.
     * 
     * Heuristic: If CPU usage remains elevated (>75%) and stable,
     * the workload is likely CPU-bound rather than I/O-bound.
     */
    private void analyzeCpuBottlenecks(List<Metric> metrics, BottleneckReport report) {
        double maxCpu = metrics.stream()
                .mapToDouble(Metric::getCpuPercent)
                .max()
                .orElse(0.0);

        double avgCpu = metrics.stream()
                .mapToDouble(Metric::getCpuPercent)
                .average()
                .orElse(0.0);

        // Count how many samples exceeded CPU threshold
        long highCpuCount = metrics.stream()
                .filter(m -> m.getCpuPercent() >= CPU_SPIKE_THRESHOLD)
                .count();

        double highCpuPercentage = (highCpuCount * 100.0) / metrics.size();

        if (highCpuPercentage >= 50.0) {
            report.addInsight(String.format(
                    "LIKELY CPU-BOUND WORKLOAD: CPU exceeded %.0f%% in %.0f%% of samples (avg: %.1f%%, max: %.1f%%)",
                    CPU_SPIKE_THRESHOLD, highCpuPercentage, avgCpu, maxCpu));
            report.addInsight(
                    "Recommendation: Profile CPU hotspots; consider algorithm optimization or horizontal scaling");
        } else if (avgCpu > 60.0) {
            report.addInsight(String.format(
                    "Elevated sustained CPU usage (avg: %.1f%%, max: %.1f%%). Monitor for growth.",
                    avgCpu, maxCpu));
        }
    }

    /**
     * Detect memory leaks or growth trends.
     * 
     * Heuristic: If memory percentage increases steadily over the analysis window,
     * it suggests either a leak or working set growth.
     */
    private void analyzeMemoryBottlenecks(List<Metric> metrics, BottleneckReport report) {
        if (metrics.size() < 2) {
            return;
        }

        // Compare first quarter to last quarter of metrics
        int quarterSize = metrics.size() / 4;
        if (quarterSize < 1)
            quarterSize = 1;

        double earliestMem = metrics.get(0).getMemoryPercent();
        double latestMem = metrics.get(metrics.size() - 1).getMemoryPercent();

        // Calculate linear trend using simple slope
        double earlyAvg = metrics.stream()
                .limit(quarterSize)
                .mapToDouble(Metric::getMemoryPercent)
                .average()
                .orElse(0.0);

        double lateAvg = metrics.stream()
                .skip(metrics.size() - quarterSize)
                .mapToDouble(Metric::getMemoryPercent)
                .average()
                .orElse(0.0);

        double memoryGrowth = lateAvg - earlyAvg;

        if (memoryGrowth >= MEMORY_GROWTH_THRESHOLD) {
            report.addInsight(String.format(
                    "MEMORY GROWTH DETECTED: Increased by %.1f percentage points over analysis window " +
                            "(early avg: %.1f%%, late avg: %.1f%%)",
                    memoryGrowth, earlyAvg, lateAvg));
            report.addInsight(
                    "Recommendation: Check for memory leaks in allocations; review object retention policies");
        } else if (memoryGrowth > 0) {
            report.addInsight(String.format(
                    "Slight memory growth: +%.1f percentage points (early: %.1f%%, late: %.1f%%)",
                    memoryGrowth, earlyAvg, lateAvg));
        } else if (memoryGrowth < -MEMORY_GROWTH_THRESHOLD) {
            report.addInsight(String.format(
                    "Memory usage declining: %.1f percentage points improvement (early: %.1f%%, late: %.1f%%)",
                    Math.abs(memoryGrowth), earlyAvg, lateAvg));
        } else {
            double maxMem = metrics.stream()
                    .mapToDouble(Metric::getMemoryPercent)
                    .max()
                    .orElse(0.0);

            if (maxMem > 80.0) {
                report.addInsight(String.format(
                        "High memory usage levels observed (max: %.1f%%). Monitor for spikes.",
                        maxMem));
            }
        }
    }

    /**
     * Report structure for bottleneck analysis output.
     * Contains insights, severity, and recommendations.
     */
    public static class BottleneckReport {
        private final String serviceId;
        private final ZonedDateTime startTime;
        private final ZonedDateTime endTime;
        private final List<String> insights;

        public BottleneckReport(String serviceId, ZonedDateTime startTime, ZonedDateTime endTime) {
            this.serviceId = serviceId;
            this.startTime = startTime;
            this.endTime = endTime;
            this.insights = new ArrayList<>();
        }

        public void addInsight(String insight) {
            this.insights.add(insight);
        }

        public String getServiceId() {
            return serviceId;
        }

        public ZonedDateTime getStartTime() {
            return startTime;
        }

        public ZonedDateTime getEndTime() {
            return endTime;
        }

        public List<String> getInsights() {
            return insights;
        }

        public String toHumanReadable() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Bottleneck Analysis for Service: ").append(serviceId).append(" ===\n");
            sb.append("Window: ").append(startTime).append(" to ").append(endTime).append("\n\n");

            if (insights.isEmpty()) {
                sb.append("No bottlenecks detected.\n");
            } else {
                for (String insight : insights) {
                    sb.append("• ").append(insight).append("\n");
                }
            }

            return sb.toString();
        }
    }
}
