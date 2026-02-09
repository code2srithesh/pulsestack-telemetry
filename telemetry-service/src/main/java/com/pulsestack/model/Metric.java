package com.pulsestack.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import java.time.ZonedDateTime;

/**
 * Metric entity representing a single system performance measurement.
 * 
 * Optimized for time-series write patterns:
 * - Indexed by (service_id, timestamp) for efficient range queries
 * - CPU and memory as decimals for precise statistical analysis
 * - Timestamps stored as UTC for global consistency
 */
@Entity
@Table(name = "metrics", indexes = {
        @Index(name = "idx_service_timestamp", columnList = "service_id, measured_at"),
        @Index(name = "idx_timestamp", columnList = "measured_at")
})
public class Metric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Column(name = "service_id", nullable = false)
    private String serviceId;

    @NotNull
    @Column(name = "measured_at", nullable = false)
    private ZonedDateTime measuredAt;

    @NotNull
    @Column(name = "cpu_percent", nullable = false)
    @Min(0)
    @Max(100)
    private Double cpuPercent;

    @NotNull
    @Column(name = "memory_percent", nullable = false)
    @Min(0)
    @Max(100)
    private Double memoryPercent;

    // --- Constructors ---

    public Metric() {
    }

    public Metric(String serviceId, ZonedDateTime measuredAt,
            Double cpuPercent, Double memoryPercent) {
        this.serviceId = serviceId;
        this.measuredAt = measuredAt;
        this.cpuPercent = cpuPercent;
        this.memoryPercent = memoryPercent;
    }

    // --- Getters & Setters ---

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getServiceId() {
        return serviceId;
    }

    public void setServiceId(String serviceId) {
        this.serviceId = serviceId;
    }

    public ZonedDateTime getMeasuredAt() {
        return measuredAt;
    }

    public void setMeasuredAt(ZonedDateTime measuredAt) {
        this.measuredAt = measuredAt;
    }

    public Double getCpuPercent() {
        return cpuPercent;
    }

    public void setCpuPercent(Double cpuPercent) {
        this.cpuPercent = cpuPercent;
    }

    public Double getMemoryPercent() {
        return memoryPercent;
    }

    public void setMemoryPercent(Double memoryPercent) {
        this.memoryPercent = memoryPercent;
    }
}
