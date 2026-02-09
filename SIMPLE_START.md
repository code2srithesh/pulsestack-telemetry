# PulseStack - Quick Start (Copy & Paste)

## NO SETUP NEEDED! ✅

H2 Database is in-memory (no files to manage). Just run these 3 commands in 3 separate terminals.

---

## Terminal 1 - Start the Service
```bash
cd /Users/srithesh/Desktop/AMD-project/telemetry-service
mvn spring-boot:run
```
**WAIT until you see:** `Tomcat initialized with port(s): 9090`

---

## Terminal 2 - Start the Agent
```bash
cd /Users/srithesh/Desktop/AMD-project/metric-agent
python3 collector.py --service-id demo-api --duration 300
```
**WAIT until you see:** `Transmitted X metrics successfully`

---

## Terminal 3 - Query the Results
```bash
curl http://localhost:9090/api/metrics/services
```

**You should see:**
```json
{"count":1,"services":["demo-api"]}
```

Try analysis query:
```bash
curl http://localhost:9090/api/metrics/analyze/demo-api?hours=1
```

---

## Done! ✅

Your observability system is running and collecting metrics.
Database is in-memory (automatically created, completely automated).
