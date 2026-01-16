.PHONY: help test test-unit test-integration test-all coverage clean docker-up docker-down docker-test

# Default target
help:
	@echo "SAN-RATS Middleware - Make Targets"
	@echo ""
	@echo "Testing:"
	@echo "  make test              - Run all tests (unit + integration)"
	@echo "  make test-unit         - Run unit tests only"
	@echo "  make test-integration  - Run integration tests (requires Docker)"
	@echo "  make coverage          - Generate coverage report"
	@echo ""
	@echo "Docker:"
	@echo "  make docker-up         - Start test environment (PostgreSQL + Redis + OPA)"
	@echo "  make docker-down       - Stop test environment"
	@echo "  make docker-test       - Run tests in Docker environment"
	@echo ""
	@echo "Build:"
	@echo "  make build             - Build the middleware binary"
	@echo "  make run               - Run the middleware locally"
	@echo "  make clean             - Clean build artifacts and test data"
	@echo ""

# Build targets
build:
	@echo "Building middleware..."
	go build -o bin/middleware ./cmd/server

run: build
	@echo "Running middleware..."
	./bin/middleware

# Test targets
test: test-unit test-integration

test-unit:
	@echo "Running unit tests..."
	go test ./internal/... ./pkg/... -v -short

test-unit-db: docker-up
	@echo "Running all unit tests with database..."
	@sleep 2
	DATABASE_URL="postgresql://test:test@localhost:5432/testdb?sslmode=disable" \
	go test ./internal/... ./pkg/... -v
	@$(MAKE) docker-down

test-integration:
	@echo "Running integration tests (requires Docker)..."
	go test ./test/integration/... -v -timeout 5m

test-all:
	@echo "Running all tests with coverage..."
	go test ./... -v -cover -timeout 10m

test-all-db: docker-up
	@echo "Running all tests with database and coverage..."
	@sleep 2
	DATABASE_URL="postgresql://test:test@localhost:5432/testdb?sslmode=disable" \
	REDIS_ADDR="localhost:6379" \
	OPA_URL="http://localhost:8181" \
	go test ./... -v -cover -timeout 10m
	@$(MAKE) docker-down

# Coverage targets
coverage:
	@echo "Generating coverage report..."
	go test ./... -coverprofile=coverage.out -covermode=atomic -timeout 10m
	go tool cover -html=coverage.out -o coverage.html
	@echo "Coverage report saved to coverage.html"

coverage-integration:
	@echo "Generating integration test coverage..."
	go test ./test/integration/... -coverprofile=coverage_integration.out -timeout 5m
	go tool cover -html=coverage_integration.out -o coverage_integration.html
	@echo "Integration coverage report saved to coverage_integration.html"

# Docker targets
docker-up:
	@echo "Starting test environment..."
	docker-compose -f docker-compose.test.yml up -d postgres redis opa
	@echo "Waiting for services to be healthy..."
	@sleep 5
	@echo "Services ready!"

docker-down:
	@echo "Stopping test environment..."
	docker-compose -f docker-compose.test.yml down -v

docker-test: docker-up
	@echo "Running tests with Docker environment..."
	@sleep 2
	DATABASE_URL="postgresql://test:test@localhost:5432/testdb?sslmode=disable" \
	REDIS_ADDR="localhost:6379" \
	OPA_URL="http://localhost:8181" \
	go test ./test/integration/... -v -timeout 5m
	@$(MAKE) docker-down

docker-build:
	@echo "Building Docker image..."
	docker build -t sanrats-middleware:latest .

docker-run: docker-up
	@echo "Starting middleware in Docker..."
	docker-compose -f docker-compose.test.yml up middleware

# Database targets
migrate-up:
	@echo "Running database migrations..."
	@for file in scripts/migrations/*.sql; do \
		echo "Executing $$file..."; \
		psql $(DATABASE_URL) -f $$file; \
	done

migrate-down:
	@echo "Rolling back migrations..."
	@echo "Note: Implement down migrations in scripts/migrations/"

# Dependency targets
deps:
	@echo "Installing dependencies..."
	go mod download
	go mod verify

deps-update:
	@echo "Updating dependencies..."
	go get -u ./...
	go mod tidy

# Lint targets
lint:
	@echo "Running linters..."
	golangci-lint run ./...

fmt:
	@echo "Formatting code..."
	go fmt ./...
	gofmt -s -w .

# Clean targets
clean:
	@echo "Cleaning build artifacts..."
	rm -rf bin/
	rm -f coverage.out coverage.html
	rm -f coverage_integration.out coverage_integration.html
	@echo "Clean complete!"

clean-all: clean docker-down
	@echo "Deep clean complete!"

# Benchmark targets
bench:
	@echo "Running benchmarks..."
	go test ./... -bench=. -benchmem -run=^$ -timeout 30m

bench-integration:
	@echo "Running integration benchmarks..."
	go test ./test/integration/... -bench=. -benchmem -run=^$ -timeout 30m

# CI/CD targets
ci: deps lint test coverage
	@echo "CI pipeline complete!"

# Development targets
dev: docker-up
	@echo "Starting development environment..."
	@echo "PostgreSQL: localhost:5432"
	@echo "Redis: localhost:6379"
	@echo "OPA: localhost:8181"
	@echo ""
	@echo "Run 'make run' in another terminal to start the middleware"

# Install development tools
install-tools:
	@echo "Installing development tools..."
	go install github.com/golangci/golangci-lint/cmd/golangci-lint@latest
	go install github.com/swaggo/swag/cmd/swag@latest
	@echo "Tools installed!"

# Swagger documentation
swagger:
	@echo "Generating Swagger documentation..."
	swag init -g cmd/server/main.go -o docs
	@echo "Swagger docs generated in docs/ directory"

swagger-serve:
	@echo "Swagger UI available at: http://localhost:8080/swagger/index.html"
	@echo "Run 'make run' to start the server and access Swagger UI"
