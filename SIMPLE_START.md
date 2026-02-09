# PulseStack - Quick Start (Copy & Paste)

## NO SETUP NEEDED! ✅

SQLite is file-based. Just run these 3 commands in 3 separate terminals.

---

## Terminal 1 - Start the Service
```bash
cd /Users/srithesh/Desktop/AMD-project/telemetry-service
mvn spring-boot:run
```
**WAIT until you see:** `Started PulseStackApplication in X.XXX seconds`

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
curl http://localhost:8080/api/metrics/services
```

**You should see:**
```json
{"services":["demo-api"],"count":1}
```

Try another query:
```bash
curl http://localhost:8080/api/metrics/analyze/demo-api?hours=1
```

---

## That's it! ✅

Your observability system is now running and collecting metrics in real-time.
Database is stored in `pulsestack.db` (auto-created, no PostgreSQL needed).
