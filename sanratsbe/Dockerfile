# Multi-stage Dockerfile for SanRats Backend Services
# Build stage
FROM maven:3.9-eclipse-temurin-23 AS builder

WORKDIR /app

# Copy parent pom first for dependency resolution
COPY pom.xml .
COPY common/pom.xml common/pom.xml
COPY extension-point-sdk/pom.xml extension-point-sdk/pom.xml
COPY tabepm-service/pom.xml tabepm-service/pom.xml
COPY employee-service/pom.xml employee-service/pom.xml
COPY leave-service/pom.xml leave-service/pom.xml
COPY attendance-service/pom.xml attendance-service/pom.xml
COPY payroll-service/pom.xml payroll-service/pom.xml
COPY techcorp-customizations/pom.xml techcorp-customizations/pom.xml
COPY healthcare-customizations/pom.xml healthcare-customizations/pom.xml
COPY manufacturing-customizations/pom.xml manufacturing-customizations/pom.xml

# Download dependencies (cached layer)
RUN mvn dependency:go-offline -B

# Copy source code
COPY common/src common/src
COPY extension-point-sdk/src extension-point-sdk/src
COPY tabepm-service/src tabepm-service/src
COPY employee-service/src employee-service/src
COPY leave-service/src leave-service/src
COPY attendance-service/src attendance-service/src
COPY payroll-service/src payroll-service/src
COPY techcorp-customizations/src techcorp-customizations/src
COPY healthcare-customizations/src healthcare-customizations/src
COPY manufacturing-customizations/src manufacturing-customizations/src

# Build all modules
RUN mvn clean package -DskipTests -B

# Runtime stage for TABEPM Service
FROM eclipse-temurin:23-jre AS tabepm
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /app/tabepm-service/target/*.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "app.jar"]

# Runtime stage for Employee Service
FROM eclipse-temurin:23-jre AS employee
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /app/employee-service/target/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]

# Runtime stage for Leave Service
FROM eclipse-temurin:23-jre AS leave
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /app/leave-service/target/*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]

# Runtime stage for Attendance Service
FROM eclipse-temurin:23-jre AS attendance
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /app/attendance-service/target/*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]

# Runtime stage for Payroll Service
FROM eclipse-temurin:23-jre AS payroll
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /app/payroll-service/target/*.jar app.jar
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]

# Runtime stage for TechCorp Customizations
FROM eclipse-temurin:23-jre AS techcorp
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /app/techcorp-customizations/target/*.jar app.jar
EXPOSE 8091
ENTRYPOINT ["java", "-jar", "app.jar"]

# Runtime stage for HealthCare Customizations
FROM eclipse-temurin:23-jre AS healthcare
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /app/healthcare-customizations/target/*.jar app.jar
EXPOSE 8092
ENTRYPOINT ["java", "-jar", "app.jar"]

# Runtime stage for Manufacturing Customizations
FROM eclipse-temurin:23-jre AS manufacturing
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /app/manufacturing-customizations/target/*.jar app.jar
EXPOSE 8093
ENTRYPOINT ["java", "-jar", "app.jar"]
