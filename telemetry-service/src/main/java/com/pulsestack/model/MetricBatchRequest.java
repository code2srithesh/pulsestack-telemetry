package com.pulsestack.model;

/**
 * DTO for incoming metric batch from agents.
 * 
 * Agents send arrays of individual metric snapshots.
 * This DTO handles unmarshalling and provides a single validation point.
 */
public class MetricBatchRequest {

    private java.util.List<MetricSnapshot> metrics;

    public MetricBatchRequest() {
    }

    public MetricBatchRequest(java.util.List<MetricSnapshot> metrics) {
        this.metrics = metrics;
    }

    public java.util.List<MetricSnapshot> getMetrics() {
        return metrics;
    }

    public void setMetrics(java.util.List<MetricSnapshot> metrics) {
        this.metrics = metrics;
    }

    /**
     * Inner class: single metric snapshot from an agent.
     */
    public static class MetricSnapshot {
        private String timestamp;
        private String service_id;
        private Double cpu_percent;
        private Double memory_percent;

        public MetricSnapshot() {
        }

        public MetricSnapshot(String timestamp, String service_id,
                Double cpu_percent, Double memory_percent) {
            this.timestamp = timestamp;
            this.service_id = service_id;
            this.cpu_percent = cpu_percent;
            this.memory_percent = memory_percent;
        }

        public String getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(String timestamp) {
            this.timestamp = timestamp;
        }

        public String getService_id() {
            return service_id;
        }

        public void setService_id(String service_id) {
            this.service_id = service_id;
        }

        public Double getCpu_percent() {
            return cpu_percent;
        }

        public void setCpu_percent(Double cpu_percent) {
            this.cpu_percent = cpu_percent;
        }

        public Double getMemory_percent() {
            return memory_percent;
        }

        public void setMemory_percent(Double memory_percent) {
            this.memory_percent = memory_percent;
        }
    }
}
