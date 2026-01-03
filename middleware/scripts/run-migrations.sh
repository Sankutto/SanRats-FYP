#!/bin/bash
# Database Migration Runner
# Runs SQL migration files in order

set -e

# Configuration
DB_HOST="${POSTGRES_HOST:-localhost}"
DB_PORT="${POSTGRES_PORT:-5432}"
DB_NAME="${POSTGRES_DB:-sanratsdb}"
DB_USER="${POSTGRES_USER:-postgres}"
DB_PASSWORD="${POSTGRES_PASSWORD:-root}"

MIGRATIONS_DIR="scripts/migrations"

echo "================================"
echo "Database Migration Runner"
echo "================================"
echo ""
echo "Database: $DB_HOST:$DB_PORT/$DB_NAME"
echo "Migrations Directory: $MIGRATIONS_DIR"
echo ""

# Check if running in Docker
USE_DOCKER=false
if command -v docker &> /dev/null; then
    if docker ps --filter "name=sanrats-postgres" --format "{{.Names}}" 2>/dev/null | grep -q "sanrats-postgres"; then
        USE_DOCKER=true
        echo "✓ Using Docker container"
    fi
fi

# Function to run SQL file
run_migration() {
    local file=$1
    local filename=$(basename "$file")
    echo "Running migration: $filename"
    
    if [ "$USE_DOCKER" = true ]; then
        cat "$file" | docker compose exec -T postgres psql -U "$DB_USER" -d "$DB_NAME"
    else
        PGPASSWORD="$DB_PASSWORD" psql -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USER" -d "$DB_NAME" -f "$file"
    fi
    
    if [ $? -eq 0 ]; then
        echo "✓ $filename completed successfully"
        return 0
    else
        echo "✗ $filename failed"
        return 1
    fi
}

# Check migrations directory exists
if [ ! -d "$MIGRATIONS_DIR" ]; then
    echo "Error: Migrations directory not found: $MIGRATIONS_DIR"
    exit 1
fi

# Get all migration files
migrations=$(ls -1 "$MIGRATIONS_DIR"/*.sql 2>/dev/null | sort)

if [ -z "$migrations" ]; then
    echo "No migration files found in $MIGRATIONS_DIR"
    exit 0
fi

echo "Found migration files"
echo ""

# Run initial schema first
if [ -f "$MIGRATIONS_DIR/000_init_schema.sql" ]; then
    if ! run_migration "$MIGRATIONS_DIR/000_init_schema.sql"; then
        echo ""
        echo "Migration failed. Stopping..."
        exit 1
    fi
    echo ""
fi

# Run other migrations
for migration in $migrations; do
    filename=$(basename "$migration")
    
    # Skip init schema (already run)
    if [ "$filename" = "000_init_schema.sql" ]; then
        continue
    fi
    
    # Skip if --init-only flag
    if [ "$1" = "--init-only" ]; then
        continue
    fi
    
    if ! run_migration "$migration"; then
        echo ""
        echo "Migration failed: $filename"
        echo "You may need to manually review and fix this migration."
        echo ""
        # Continue with other migrations
    fi
    echo ""
done

echo "================================"
echo "Migration process completed"
echo "================================"
