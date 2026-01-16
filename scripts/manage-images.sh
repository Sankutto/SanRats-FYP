#!/bin/bash

# SanRats Docker Image Management Script
# This script helps manage Docker images in GitHub Container Registry

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Configuration
REGISTRY="ghcr.io"
OWNER="${GITHUB_REPOSITORY_OWNER:-sankutto}"
IMAGE_PREFIX="sanrats"

# Helper functions
print_info() {
    echo -e "${BLUE}ℹ${NC} $1"
}

print_success() {
    echo -e "${GREEN}✓${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}⚠${NC} $1"
}

print_error() {
    echo -e "${RED}✗${NC} $1"
}

print_header() {
    echo -e "\n${BLUE}===${NC} $1 ${BLUE}===${NC}\n"
}

# Check if GitHub CLI is installed
check_gh_cli() {
    if ! command -v gh &> /dev/null; then
        print_error "GitHub CLI (gh) is not installed."
        print_info "Install from: https://cli.github.com/"
        exit 1
    fi
}

# Login to GitHub Container Registry
login() {
    print_header "Login to GitHub Container Registry"
    
    if [ -z "$GITHUB_TOKEN" ]; then
        print_info "GITHUB_TOKEN not found in environment"
        print_info "Using 'gh auth token' for authentication"
        GITHUB_TOKEN=$(gh auth token)
    fi
    
    echo "$GITHUB_TOKEN" | docker login ghcr.io -u "$GITHUB_USERNAME" --password-stdin
    print_success "Logged in to $REGISTRY"
}

# List available images
list_images() {
    print_header "Available SanRats Images"
    
    echo "Middleware:"
    echo "  $REGISTRY/$OWNER/$IMAGE_PREFIX-middleware"
    echo ""
    echo "Admin Frontend:"
    echo "  $REGISTRY/$OWNER/$IMAGE_PREFIX-admin"
    echo ""
    echo "Backend Services:"
    echo "  $REGISTRY/$OWNER/$IMAGE_PREFIX-backend"
    echo ""
    
    print_info "Use 'docker images' to see locally pulled images"
}

# Pull images
pull_images() {
    local tag="${1:-latest}"
    local services="${2:-all}"
    
    print_header "Pulling Images (tag: $tag)"
    
    if [[ "$services" == "all" ]] || [[ "$services" == *"middleware"* ]]; then
        print_info "Pulling middleware..."
        docker pull "$REGISTRY/$OWNER/$IMAGE_PREFIX-middleware:$tag"
        print_success "Middleware pulled"
    fi
    
    if [[ "$services" == "all" ]] || [[ "$services" == *"admin"* ]]; then
        print_info "Pulling admin frontend..."
        docker pull "$REGISTRY/$OWNER/$IMAGE_PREFIX-admin:$tag"
        print_success "Admin frontend pulled"
    fi
    
    if [[ "$services" == "all" ]] || [[ "$services" == *"backend"* ]]; then
        print_info "Pulling backend services..."
        docker pull "$REGISTRY/$OWNER/$IMAGE_PREFIX-backend:$tag"
        print_success "Backend services pulled"
    fi
    
    print_success "All requested images pulled successfully"
}

# Tag images for local use
tag_local() {
    local remote_tag="${1:-latest}"
    local local_tag="${2:-local}"
    
    print_header "Tagging Images for Local Use"
    
    print_info "Tagging middleware..."
    docker tag "$REGISTRY/$OWNER/$IMAGE_PREFIX-middleware:$remote_tag" "sanrats-middleware:$local_tag"
    
    print_info "Tagging admin..."
    docker tag "$REGISTRY/$OWNER/$IMAGE_PREFIX-admin:$remote_tag" "sanrats-admin:$local_tag"
    
    print_info "Tagging backend..."
    docker tag "$REGISTRY/$OWNER/$IMAGE_PREFIX-backend:$remote_tag" "sanrats-backend:$local_tag"
    
    print_success "Images tagged as 'sanrats-*:$local_tag'"
}

# Show image info
show_info() {
    local service="$1"
    local tag="${2:-latest}"
    
    print_header "Image Information: $service"
    
    local image="$REGISTRY/$OWNER/$IMAGE_PREFIX-$service:$tag"
    
    if docker image inspect "$image" &> /dev/null; then
        echo "Image: $image"
        echo ""
        docker image inspect "$image" --format='Size: {{.Size}} bytes ({{ printf "%.2f" (divf .Size 1048576) }} MB)'
        echo ""
        docker image inspect "$image" --format='Created: {{.Created}}'
        echo ""
        docker image inspect "$image" --format='Architecture: {{.Architecture}}'
        echo ""
        echo "Labels:"
        docker image inspect "$image" --format='{{range $k, $v := .Config.Labels}}  {{$k}}: {{$v}}{{println}}{{end}}'
    else
        print_warning "Image not found locally. Pull it first with:"
        echo "  $0 pull $tag $service"
    fi
}

# Clean up old images
cleanup() {
    print_header "Cleanup Old Images"
    
    print_info "Removing dangling images..."
    docker image prune -f
    
    print_info "Listing SanRats images..."
    docker images | grep -E "sanrats|$REGISTRY/$OWNER/$IMAGE_PREFIX" || print_warning "No SanRats images found"
    
    echo ""
    read -p "Do you want to remove all SanRats images? (y/N): " -n 1 -r
    echo
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        docker images | grep -E "sanrats|$REGISTRY/$OWNER/$IMAGE_PREFIX" | awk '{print $1":"$2}' | xargs -r docker rmi
        print_success "Cleanup complete"
    else
        print_info "Cleanup cancelled"
    fi
}

# Trigger workflow
trigger_build() {
    local services="${1:-all}"
    
    print_header "Triggering Docker Build Workflow"
    
    check_gh_cli
    
    print_info "Triggering build for: $services"
    gh workflow run docker-publish.yml -f services="$services"
    
    print_success "Workflow triggered"
    print_info "Monitor progress at: https://github.com/$OWNER/SanRats-FYP/actions"
}

# Show usage
usage() {
    cat << EOF
SanRats Docker Image Management

Usage: $0 <command> [options]

Commands:
    login                       Login to GitHub Container Registry
    list                        List available images
    pull <tag> [services]       Pull images (default: latest, all)
    tag <remote_tag> <local_tag> Tag images for local use
    info <service> [tag]        Show image information
    cleanup                     Clean up old images
    trigger [services]          Trigger GitHub workflow build
    help                        Show this help message

Services:
    all, middleware, admin, backend

Examples:
    $0 login
    $0 pull latest
    $0 pull v1.0.0 middleware
    $0 tag latest dev
    $0 info middleware latest
    $0 trigger middleware,admin
    $0 cleanup

Environment Variables:
    GITHUB_TOKEN                GitHub personal access token
    GITHUB_USERNAME             GitHub username
    GITHUB_REPOSITORY_OWNER     Repository owner (default: sankutto)

EOF
}

# Main script
main() {
    local command="${1:-help}"
    
    case "$command" in
        login)
            login
            ;;
        list)
            list_images
            ;;
        pull)
            pull_images "${2:-latest}" "${3:-all}"
            ;;
        tag)
            if [ -z "$2" ] || [ -z "$3" ]; then
                print_error "Usage: $0 tag <remote_tag> <local_tag>"
                exit 1
            fi
            tag_local "$2" "$3"
            ;;
        info)
            if [ -z "$2" ]; then
                print_error "Usage: $0 info <service> [tag]"
                exit 1
            fi
            show_info "$2" "${3:-latest}"
            ;;
        cleanup)
            cleanup
            ;;
        trigger)
            trigger_build "${2:-all}"
            ;;
        help|--help|-h)
            usage
            ;;
        *)
            print_error "Unknown command: $command"
            echo ""
            usage
            exit 1
            ;;
    esac
}

# Run main function
main "$@"
