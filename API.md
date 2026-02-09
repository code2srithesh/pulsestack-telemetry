# PulseStack REST API Reference

## Base URL
```
http://localhost:8080/api/metrics
```

---

## Endpoints

### 1. POST `/ingest`
**Metric batch ingestion endpoint.**

Agents submit batches of metric snapshots. Optimized for high-frequency writes.

**Request Headers:**
```
Content-Type: application/json
```

**Request Body:**
```json
{
  "metrics": [
    {
      "timestamp": "2026-02-09T10:30:45.123Z",
      "service_id": "api-service-1",
      "cpu_percent": 45.5,
      "memory_percent": 62.3
    },
    {
      "timestamp": "2026-02-09T10:30:50.456Z",
      "service_id": "api-service-1",
      "cpu_percent": 48.2,
      "memory_percent": 63.1
    }
  ]
}
```

**Field Definitions:**
- `timestamp` (string, ISO 8601): UTC timestamp of metric collection (required)
- `service_id` (string): Unique identifier for monitored service (required)
- `cpu_percent` (number): CPU usage 0-100% (required)
- `memory_percent` (number): Memory usage 0-100% (required)

**Response (200 OK):**
```json
{
  "status": "accepted",
  "message": "Metrics queued for persistence"
}
```

**Response (500 Internal Server Error):**
```json
{
  "status": "error",
  "message": "Failed to persist metrics; check service logs"
}
```

**Example:**
```bash
curl -X POST http://localhost:8080/api/metrics/ingest \
  -H "Content-Type: application/json" \
  -d '{
    "metrics": [
      {
        "timestamp": "2026-02-09T10:30:45Z",
        "service_id": "api-1",
        "cpu_percent": 50,
        "memory_percent": 60
      }
    ]
  }'
```

---

### 2. GET `/services`
**List all monitored service IDs.**

Returns distinct service identifiers with at least one metric in the database.

**Query Parameters:** None

**Response (200 OK):**
```json
{
  "services": [
    "api-service-1",
    "background-worker-2",
    "cache-layer",
    "database-proxy"
  ],
  "count": 4
}
```

**Example:**
```bash
curl http://localhost:8080/api/metrics/services
```

---

### 3. GET `/analyze/{serviceId}`
**Analyze a service for performance bottlenecks.**

Runs bottleneck detection heuristics over a time window. Returns human-readable insights with recommendations.

**Path Parameters:**
- `serviceId` (string): The service to analyze (required)

**Query Parameters:**
- `hours` (integer): How far back to analyze, default 1, range [1, 168] (optional)

**Response (200 OK):**
```json
{
  "service_id": "api-service-1",
  "analysis_window_hours": 2,
  "start_time": "2026-02-09T08:00:00Z",
  "end_time": "2026-02-09T10:00:00Z",
  "insights": [
    "LIKELY CPU-BOUND WORKLOAD: CPU exceeded 75% in 73% of samples (avg: 81.2%, max: 95.3%)",
    "Recommendation: Profile CPU hotspots; consider algorithm optimization or horizontal scaling"
  ],
  "summary": "=== Bottleneck Analysis for Service: api-service-1 ===\nWindow: 2026-02-09T08:00:00Z to 2026-02-09T10:00:00Z\n\n• LIKELY CPU-BOUND WORKLOAD: CPU exceeded 75% in 73% of samples (avg: 81.2%, max: 95.3%)\n• Recommendation: Profile CPU hotspots; consider algorithm optimization or horizontal scaling\n"
}
```

**Response (400 Bad Request):**
```json
{
  "error": "hours must be between 1 and 168"
}
```

**Response (200 with no bottlenecks):**
```json
{
  "service_id": "cache-layer",
  "analysis_window_hours": 1,
  "start_time": "2026-02-09T09:30:00Z",
  "end_time": "2026-02-09T10:30:00Z",
  "insights": [
    "No bottlenecks detected."
  ],
  "summary": "=== Bottleneck Analysis for Service: cache-layer ===\nWindow: 2026-02-09T09:30:00Z to 2026-02-09T10:30:00Z\n\n• No bottlenecks detected.\n"
}
```

**Examples:**
```bash
# Analyze last 1 hour (default)
curl http://localhost:8080/api/metrics/analyze/api-service-1

# Analyze last 24 hours
curl http://localhost:8080/api/metrics/analyze/api-service-1?hours=24

# Analyze last 7 days
curl http://localhost:8080/api/metrics/analyze/api-service-1?hours=168
```

---

### 4. GET `/health`
**Service health check.**

Simple health endpoint for load balancers and monitoring.

**Query Parameters:** None

**Response (200 OK):**
```json
{
  "status": "healthy",
  "service": "PulseStack Telemetry"
}
```

**Example:**
```bash
curl http://localhost:8080/api/metrics/health
```

---

## Error Handling

All endpoints return appropriate HTTP status codes:

| Status | Meaning |
|--------|---------|
| 200 | Success |
| 400 | Bad request (invalid parameters) |
| 500 | Server error (database down, etc.) |

Agents should:
1. Validate metric values before submission
2. Retry on 500 with exponential backoff
3. Log 400 errors for diagnostic investigation

---

## Rate Limiting & Throttling

**Not implemented** — Service accepts all requests. To prevent overload:

- Configure HikariCP connection pool size (default: 10)
- Set agent batch sizes and intervals appropriately
- Add nginx/HAProxy reverse proxy for rate limiting if needed

---

## Data Format Requirements

### Timestamp Format
Must be ISO 8601 with timezone:
```
Valid:   2026-02-09T10:30:45.123Z
Valid:   2026-02-09T10:30:45+00:00
Invalid: 2026-02-09 10:30:45
Invalid: 02/09/2026 10:30 AM
```

### Service ID
- Alphanumeric + hyphens + underscores
- Max 255 characters
- Examples: `api-service-1`, `background_worker_2`, `cache_layer`

### Percentage Values
- Range: 0.0 to 100.0
- Precision: 0.01 (two decimal places)
- Examples: `45.5`, `100.0`, `0.0`

---

## Integration Examples

### Python Requests Library
```python
import requests
import json
from datetime import datetime

url = "http://localhost:8080/api/metrics/ingest"
payload = {
    "metrics": [
        {
            "timestamp": datetime.utcnow().isoformat() + "Z",
            "service_id": "my-service",
            "cpu_percent": 50.0,
            "memory_percent": 75.0
        }
    ]
}

response = requests.post(url, json=payload)
print(response.status_code, response.json())
```

### JavaScript / Node.js
```javascript
const url = "http://localhost:8080/api/metrics/ingest";
const payload = {
  metrics: [
    {
      timestamp: new Date().toISOString(),
      service_id: "my-service",
      cpu_percent: 50.0,
      memory_percent: 75.0
    }
  ]
};

fetch(url, {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify(payload)
})
.then(r => r.json())
.then(data => console.log(data));
```

### Bash / curl
```bash
curl -X POST http://localhost:8080/api/metrics/ingest \
  -H "Content-Type: application/json" \
  -d @payload.json
```

Where `payload.json`:
```json
{
  "metrics": [
    {
      "timestamp": "2026-02-09T10:30:45Z",
      "service_id": "my-service",
      "cpu_percent": 50.0,
      "memory_percent": 75.0
    }
  ]
}
```

---

## Performance Notes

- **Batch Size:** Larger batches (20+) reduce HTTP overhead but increase latency
- **Flush Interval:** 60 seconds is a reasonable default (12 samples at 5s interval)
- **Concurrent Clients:** Service handles 500+ req/s with default pool size
- **Query Latency:** <100ms for typical 1-hour analysis windows

---

## Troubleshooting

**Q: Agent gets 500 error on ingest**
- Check if PostgreSQL is running and schema is initialized
- Verify database connection in `application.properties`
- Check Spring Boot logs for specific error

**Q: Analysis returns empty insights**
- Ensure ≥5 metrics collected in analysis window
- Verify service_id matches between agent submission and query
- Wait for background metrics processing

**Q: Timestamps are in wrong timezone**
- All timestamps MUST be ISO 8601 with Z (UTC) suffix
- Agent's `collector.py` uses `datetime.utcnow()`
- Service stores in UTC; queries are timezone-aware

---

## OpenAPI / Swagger

Swagger UI not included to keep project minimal. For OpenAPI spec, see `OPENAPI.yaml` (if generated).

---

## Change Log

### Version 1.0.0 (2026-02-09)
- Initial release
- Core endpoints: `/ingest`, `/services`, `/analyze/{serviceId}`, `/health`
- Bottleneck detection for CPU saturation and memory trends
