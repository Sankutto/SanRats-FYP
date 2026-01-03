#!/bin/bash

# SanRats Backend - Docker Management Script for Linux/Mac

set -e

BLUE='\033[0;34m'
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

print_header() {
    echo -e "${BLUE}================================${NC}"
    echo -e "${BLUE}SanRats Backend - Docker Manager${NC}"
    echo -e "${BLUE}================================${NC}"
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

start_services() {
    print_info "Starting all services..."
    if docker-compose up -d; then
        print_success "Services started successfully!"
        echo ""
        print_info "Waiting for services to be healthy..."
        sleep 30
        echo ""
        print_info "Service Status:"
        docker-compose ps
    else
        print_error "Failed to start services"
        exit 1
    fi
}

stop_services() {
    print_info "Stopping all services..."
    if docker-compose down; then
        print_success "Services stopped successfully!"
    else
        print_error "Failed to stop services"
        exit 1
    fi
}

restart_services() {
    print_info "Restarting all services..."
    if docker-compose restart; then
        print_success "Services restarted successfully!"
    else
        print_error "Failed to restart services"
        exit 1
    fi
}

view_logs() {
    print_info "Fetching logs (press Ctrl+C to exit)..."
    docker-compose logs -f
}

check_status() {
    print_info "Service Status:"
    docker-compose ps
    echo ""
    print_info "Resource Usage:"
    docker stats --no-stream
}

build_services() {
    print_info "Building all services (this may take several minutes)..."
    if docker-compose build --parallel; then
        print_success "Build completed successfully!"
    else
        print_error "Build failed"
        exit 1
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

start_dev_mode() {
    print_info "Starting development mode (infrastructure only)..."
    if docker-compose -f docker-compose.dev.yml up -d; then
        print_success "Infrastructure services started!"
        echo ""
        print_info "PostgreSQL: localhost:5432"
        print_info "Redis: localhost:6379"
        echo ""
        print_info "You can now run your services from your IDE."
    else
        print_error "Failed to start infrastructure"
        exit 1
    fi
}

show_menu() {
    print_header
    echo "1. Start all services"
    echo "2. Stop all services"
    echo "3. Restart all services"
    echo "4. View logs"
    echo "5. Check status"
    echo "6. Build services"
    echo "7. Clean (remove containers and volumes)"
    echo "8. Start dev mode (infrastructure only)"
    echo "9. Help"
    echo "0. Exit"
    echo ""
    read -p "Enter your choice: " choice
    
    case $choice in
        1) start_services ;;
        2) stop_services ;;
        3) restart_services ;;
        4) view_logs ;;
        5) check_status ;;
        6) build_services ;;
        7) clean_all ;;
        8) start_dev_mode ;;
        9) show_help ;;
        0) exit 0 ;;
        *) print_error "Invalid choice"; show_menu ;;
    esac
}

show_help() {
    print_header
    echo "Usage: ./docker-manage.sh [command]"
    echo ""
    echo "Commands:"
    echo "  start       Start all services"
    echo "  stop        Stop all services"
    echo "  restart     Restart all services"
    echo "  logs        View logs (follow mode)"
    echo "  status      Check service status and resource usage"
    echo "  build       Build all services"
    echo "  clean       Remove containers and volumes (WARNING: data loss!)"
    echo "  dev         Start dev mode (infrastructure only)"
    echo "  help        Show this help message"
    echo ""
    echo "Examples:"
    echo "  ./docker-manage.sh start"
    echo "  ./docker-manage.sh logs"
    echo "  ./docker-manage.sh"
    echo ""
}

# Main script
print_header

if [ $# -eq 0 ]; then
    show_menu
else
    case $1 in
        start) start_services ;;
        stop) stop_services ;;
        restart) restart_services ;;
        logs) view_logs ;;
        status) check_status ;;
        build) build_services ;;
        clean) clean_all ;;
        dev) start_dev_mode ;;
        help) show_help ;;
        *) print_error "Unknown command: $1"; show_help; exit 1 ;;
    esac
fi
