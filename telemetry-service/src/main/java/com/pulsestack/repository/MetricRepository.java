package com.pulsestack.repository;

import com.pulsestack.model.Metric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Repository for Metric persistence.
 * 
 * Optimized for time-series queries:
 * - Range queries by timestamp for analysis windows
 * - Filtered by service_id for per-service analysis
 * - Batch insert for high-throughput scenarios
 */
@Repository
public interface MetricRepository extends JpaRepository<Metric, Long> {

    /**
     * Find all metrics for a service within a time window.
     * Used for bottleneck analysis across time intervals.
     */
    @Query("SELECT m FROM Metric m WHERE m.serviceId = :serviceId " +
            "AND m.measuredAt BETWEEN :startTime AND :endTime " +
            "ORDER BY m.measuredAt ASC")
    List<Metric> findByServiceIdAndTimeRange(String serviceId,
            ZonedDateTime startTime,
            ZonedDateTime endTime);

    /**
     * Find the latest N metrics for a service.
     * Used for recent performance assessment.
     */
    @Query(value = "SELECT * FROM metrics WHERE service_id = :serviceId " +
            "ORDER BY measured_at DESC LIMIT :limit", nativeQuery = true)
    List<Metric> findLatestForService(String serviceId, int limit);

    /**
     * Find all distinct service IDs in the database.
     * Used for dashboard and multi-service analysis.
     */
    @Query("SELECT DISTINCT m.serviceId FROM Metric m ORDER BY m.serviceId")
    List<String> findAllServiceIds();
}
