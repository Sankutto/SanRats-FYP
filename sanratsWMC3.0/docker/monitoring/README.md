# Monitoring Stack

This folder provisions Prometheus + Grafana for WMC research metrics.

## Services
- Prometheus: `http://localhost:9090`
- Grafana: `http://localhost:3010`
  - Username: `admin`
  - Password: `admin123`

## Dashboard
- `WMC Policy-Driven Metrics` (auto-loaded)

## Start
```bash
docker compose -f sanratsWMC3.0/docker/docker-compose.yml up -d --build custom-engine prometheus grafana
```

## Metrics Endpoint
- WMC custom-engine metrics: `http://localhost:8181/actuator/prometheus`
