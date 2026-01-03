#!/bin/bash

# SanRats Complete System - Docker Start Script

set -e

BLUE='\033[0;34m'
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

print_header() {
    echo -e "${BLUE}=======================================${NC}"
    echo -e "${BLUE}SanRats Multi-Tenant HR Management System${NC}"
    echo -e "${BLUE}=======================================${NC}"
    echo ""
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

print_error() {
    echo -e "${RED}✗ $1${NC}"
}

print_warning() {
    echo -e "${YELLOW}⚠ $1${NC}"
}

print_info() {
    echo -e "${BLUE}ℹ $1${NC}"
}

show_endpoints() {
    echo ""
    print_info "Service Endpoints:"
    echo "=================="
    echo ""
    echo "Infrastructure:"
    echo "  PostgreSQL:     localhost:5432"
    echo "  Redis:          localhost:6379"
    echo ""
    echo "Backend Services:"
    echo "  TABEPM:         http://localhost:8085"
    echo "  Employee:       http://localhost:8081"
    echo "  Leave:          http://localhost:8082"
    echo "  Attendance:     http://localhost:8083"
    echo "  Payroll:        http://localhost:8084"
    echo "  TechCorp:       http://localhost:8091"
    echo "  HealthCare:     http://localhost:8092"
    echo "  Manufacturing:  http://localhost:8093"
    echo ""
    echo "Middleware:"
    echo "  API Gateway:    http://localhost:8080"
    echo ""
    echo "Frontend:"
    echo "  Admin UI:       http://localhost:3001"
    echo ""
    echo "API Documentation:"
    echo "  Swagger UI:     http://localhost:8085/swagger-ui.html"
    echo ""
}

show_backend_endpoints() {
    echo ""
    print_info "Backend Endpoints:"
    echo "=================="
    echo "  TABEPM:         http://localhost:8085"
    echo "  Employee:       http://localhost:8081"
    echo "  Leave:          http://localhost:8082"
    echo "  Attendance:     http://localhost:8083"
    echo "  Payroll:        http://localhost:8084"
    echo ""
}

start_full() {
    print_info "Starting complete SanRats system..."
    echo "This includes:"
    echo "  - Infrastructure (PostgreSQL, Redis)"
    echo "  - Backend Services (8 microservices)"
    echo "  - Middleware (API Gateway)"
    echo "  - Admin UI"
    echo ""
    
    if docker-compose up -d; then
        print_success "System started successfully!"
        echo ""
        print_info "Waiting for services to be healthy..."
        sleep 60
        show_endpoints
    else
        print_error "Failed to start system"
        exit 1
    fi
}

start_dev() {
    print_info "Starting development mode (infrastructure only)..."
    
    if docker-compose -f docker-compose.dev.yml up -d; then
        print_success "Infrastructure started!"
        echo ""
        echo "PostgreSQL: localhost:5432"
        echo "Redis: localhost:6379"
        echo ""
        print_info "You can now run your services from your IDE."
    else
        print_error "Failed to start infrastructure"
        exit 1
    fi
}

start_backend() {
    print_info "Starting backend services only..."
    
    if docker-compose up -d postgres redis tabepm-service employee-service leave-service attendance-service payroll-service techcorp-customizations healthcare-customizations manufacturing-customizations; then
        print_success "Backend services started!"
        sleep 30
        show_backend_endpoints
    else
        print_error "Failed to start backend services"
        exit 1
    fi
}

start_frontend() {
    print_info "Starting frontend + middleware + infrastructure..."
    
    if docker-compose up -d postgres redis middleware admin-ui; then
        print_success "Frontend stack started!"
        echo ""
        echo "Middleware: http://localhost:8080"
        echo "Admin UI: http://localhost:3001"
    else
        print_error "Failed to start frontend stack"
        exit 1
    fi
}

stop_all() {
    print_info "Stopping all services..."
    
    if docker-compose down; then
        print_success "Services stopped successfully!"
    else
        print_error "Failed to stop services"
        exit 1
    fi
}

check_status() {
    print_info "Service Status:"
    docker-compose ps
    echo ""
    print_info "Resource Usage:"
    docker stats --no-stream
}

view_logs() {
    print_info "Fetching logs (press Ctrl+C to exit)..."
    read -p "Enter service name (or leave empty for all): " service
    
    if [ -z "$service" ]; then
        docker-compose logs -f
    else
        docker-compose logs -f "$service"
    fi
}

clean_all() {
    print_warning "WARNING: This will remove all containers, networks, and volumes."
    print_warning "All data will be lost!"
    read -p "Are you sure? (yes/no): " confirm
    
    if [ "$confirm" = "yes" ]; then
        print_info "Cleaning up..."
        docker-compose down -v
        docker system prune -f
        print_success "Cleanup completed!"
    else
        print_info "Cleanup cancelled."
    fi
}

show_menu() {
    print_header
    echo "Select deployment mode:"
    echo ""
    echo "1. Full System (All services)"
    echo "2. Development Mode (Infrastructure only)"
    echo "3. Backend Only (No frontend)"
    echo "4. Frontend + Middleware + Infrastructure"
    echo "5. Stop All Services"
    echo "6. Check Status"
    echo "7. View Logs"
    echo "8. Clean Everything (WARNING: Data loss!)"
    echo "9. Help"
    echo "0. Exit"
    echo ""
    read -p "Enter your choice: " choice
    
    case $choice in
        1) start_full ;;
        2) start_dev ;;
        3) start_backend ;;
        4) start_frontend ;;
        5) stop_all ;;
        6) check_status ;;
        7) view_logs ;;
        8) clean_all ;;
        9) show_help ;;
        0) exit 0 ;;
        *) print_error "Invalid choice"; show_menu ;;
    esac
}

show_help() {
    print_header
    echo "Usage: ./docker-start.sh [command]"
    echo ""
    echo "Commands:"
    echo "  full        Start complete system (all services)"
    echo "  dev         Start development mode (infrastructure only)"
    echo "  backend     Start backend services only"
    echo "  frontend    Start frontend + middleware + infrastructure"
    echo "  stop        Stop all services"
    echo "  status      Check service status"
    echo "  logs        View logs"
    echo "  clean       Remove everything (WARNING: data loss!)"
    echo "  help        Show this help"
    echo ""
    echo "Examples:"
    echo "  ./docker-start.sh full"
    echo "  ./docker-start.sh dev"
    echo "  ./docker-start.sh logs"
    echo ""
}

# Main script
print_header

if [ $# -eq 0 ]; then
    show_menu
else
    case $1 in
        full) start_full ;;
        dev) start_dev ;;
        backend) start_backend ;;
        frontend) start_frontend ;;
        stop) stop_all ;;
        status) check_status ;;
        logs) view_logs ;;
        clean) clean_all ;;
        help) show_help ;;
        *) print_error "Unknown command: $1"; show_help; exit 1 ;;
    esac
fi
