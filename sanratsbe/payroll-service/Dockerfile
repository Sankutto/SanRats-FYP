FROM python:3.12-slim

# Install curl for health checks
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*

WORKDIR /app

# Copy SDK first (dependency of the service)
COPY tabepm_sdk/ /app/tabepm_sdk/

# Copy requirements and install dependencies
COPY payroll-service/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# Copy application code
COPY payroll-service/app/ /app/app/

EXPOSE 8084

CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8084"]
