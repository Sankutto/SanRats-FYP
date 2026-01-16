# CI/CD Workflows

This directory contains GitHub Actions workflows for automated testing, building, and deployment of the SanRats platform.

## Workflows Overview

### 1. Middleware CI Pipeline (`middleware-ci.yml`)

**Purpose:** Continuous Integration for the Go-based middleware service

**Triggers:**
- Push to `main` or `develop` branches (when middleware files change)
- Pull requests to `main` or `develop` branches (when middleware files change)
- Manual workflow dispatch

**Jobs:**
1. **Lint & Format Check** - Go code formatting and linting
2. **Unit Tests** - Tests for internal packages
3. **Integration Tests** - Full system integration tests with PostgreSQL, Redis, and OPA
4. **Coverage Report** - Merges coverage reports and checks thresholds
5. **Build Binary** - Compiles Go binaries
6. **Docker Build Test** - Validates Docker image builds
7. **Security Scan** - Runs Gosec security scanner

**Coverage Threshold:** 70% minimum

### 2. Docker Publish Pipeline (`docker-publish.yml`)

**Purpose:** Build and publish Docker images to GitHub Container Registry

**Triggers:**
- Push to `main` or `develop` branches
- Git tags matching `v*.*.*` pattern
- Pull requests to `main` or `develop` branches
- Manual workflow dispatch (with service selection)

**Built Images:**
- `ghcr.io/[owner]/sanrats-middleware` - Go middleware service
- `ghcr.io/[owner]/sanrats-admin` - Admin frontend (React/Vue)
- `ghcr.io/[owner]/sanrats-backend` - Backend services (Spring Boot)

**Features:**
- **Smart Change Detection** - Only builds changed services (except on main/tags)
- **Multi-platform Builds** - Supports linux/amd64 and linux/arm64
- **Build Cache** - Uses GitHub Actions cache for faster builds
- **Automatic Tagging:**
  - Branch name (e.g., `develop`, `feat-branch`)
  - PR number (e.g., `pr-123`)
  - Semantic versions (e.g., `v1.0.0`, `1.0`, `1`)
  - Commit SHA (e.g., `main-abc1234`)
  - `latest` tag for main branch
- **Security Scanning** - Trivy vulnerability scanning with SARIF reports
- **Build Summary** - Comprehensive summary in GitHub Actions UI

## Usage

### Running Workflows Manually

#### Middleware CI
```bash
# Via GitHub CLI
gh workflow run middleware-ci.yml

# Via GitHub UI
Actions → Middleware CI Pipeline → Run workflow
```

#### Docker Publish
```bash
# Build all services
gh workflow run docker-publish.yml

# Build specific services
gh workflow run docker-publish.yml -f services=middleware,admin
```

### Pulling Published Images

```bash
# Login to GitHub Container Registry
echo $GITHUB_TOKEN | docker login ghcr.io -u USERNAME --password-stdin

# Pull images
docker pull ghcr.io/[owner]/sanrats-middleware:latest
docker pull ghcr.io/[owner]/sanrats-admin:latest
docker pull ghcr.io/[owner]/sanrats-backend:latest

# Pull specific version
docker pull ghcr.io/[owner]/sanrats-middleware:v1.0.0
```

### Using Images in Production

Update your `docker-compose.yml`:

```yaml
services:
  middleware:
    image: ghcr.io/[owner]/sanrats-middleware:v1.0.0
    # ... rest of config

  admin:
    image: ghcr.io/[owner]/sanrats-admin:v1.0.0
    # ... rest of config

  backend:
    image: ghcr.io/[owner]/sanrats-backend:v1.0.0
    # ... rest of config
```

## Image Tagging Strategy

| Trigger | Tags Generated |
|---------|----------------|
| Push to `main` | `main`, `latest`, `main-<sha>` |
| Push to `develop` | `develop`, `develop-<sha>` |
| Tag `v1.2.3` | `v1.2.3`, `1.2`, `1`, `latest` |
| Pull Request #42 | `pr-42` |
| Branch `feat/api` | `feat-api`, `feat-api-<sha>` |

## Security

### Container Scanning
All published images are scanned with Trivy for:
- OS vulnerabilities
- Application dependencies
- Misconfigurations
- Exposed secrets

Results are uploaded to GitHub Security → Code scanning alerts.

### Secrets Management
Required secrets:
- `GITHUB_TOKEN` - Automatically provided by GitHub Actions
- No additional secrets needed for basic functionality

### Image Visibility
Images are published as public by default. To make them private:
1. Go to Package settings
2. Change visibility to Private
3. Configure access permissions

## Monitoring and Debugging

### View Workflow Runs
```bash
# List recent runs
gh run list --workflow=middleware-ci.yml

# View run details
gh run view <run-id>

# View logs
gh run view <run-id> --log
```

### Common Issues

#### Build Failed - Out of Disk Space
- Workflows use GitHub-hosted runners with limited disk space
- Solution: Clean up intermediate layers or use self-hosted runners

#### Push Failed - Authentication Error
- Ensure `packages: write` permission is enabled
- Check if repository owner matches image registry path

#### Tests Failed - Service Timeout
- Integration tests may timeout if services start slowly
- Increase timeout values in workflow configuration

#### Change Detection Not Working
- Ensure `fetch-depth: 0` in checkout action
- Check that file paths in `paths` filter are correct

## Performance Optimization

### Build Cache
- Workflows use GitHub Actions cache (type=gha)
- Cache is shared across workflow runs
- Typical cache hit saves 2-5 minutes per build

### Parallel Execution
- Docker builds run in parallel when multiple services change
- Each service has independent job for faster execution

### Multi-platform Builds
- Disabled by default for faster builds
- Enable for production releases:
  ```yaml
  platforms: linux/amd64,linux/arm64
  ```

## Local Testing

Test workflows locally using [act](https://github.com/nektos/act):

```bash
# Install act
# macOS: brew install act
# Windows: choco install act-cli

# Run middleware CI
act -W .github/workflows/middleware-ci.yml

# Run docker publish (dry-run)
act -W .github/workflows/docker-publish.yml -n
```

## Maintenance

### Updating Dependencies

#### Go Dependencies (Middleware)
Automatically updated by Dependabot if configured, or manually:
```bash
cd middleware
go get -u ./...
go mod tidy
```

#### Docker Base Images
Update in respective Dockerfiles:
- Middleware: `golang:1.24.6` → `golang:1.25.0`
- Backend: `openjdk:17` → `openjdk:21`
- Admin: `node:20` → `node:22`

#### GitHub Actions
Update action versions in workflow files:
```yaml
uses: actions/checkout@v4  # Check for @v5
uses: docker/build-push-action@v5  # Check for latest
```

## Extending Workflows

### Adding New Services

1. Add new job in `docker-publish.yml`:
```yaml
build-newservice:
  name: Build New Service
  runs-on: ubuntu-latest
  needs: prepare
  if: needs.prepare.outputs.newservice == 'true'
  # ... similar to existing jobs
```

2. Update change detection in `prepare` job
3. Add service to matrix in security-scan job

### Adding New Tests

1. Create new test job in `middleware-ci.yml`:
```yaml
e2e-tests:
  name: E2E Tests
  runs-on: ubuntu-latest
  needs: [build]
  steps:
    # ... test steps
```

2. Add to `needs` array in `all-checks-passed` job

### Custom Deployment

Add deployment job after successful builds:
```yaml
deploy-staging:
  name: Deploy to Staging
  runs-on: ubuntu-latest
  needs: [build-middleware, build-admin, build-backend]
  if: github.ref == 'refs/heads/develop'
  steps:
    - name: Deploy to staging environment
      run: |
        # Deployment commands
```

## Support

For issues with workflows:
1. Check workflow run logs in GitHub Actions UI
2. Review this README for common issues
3. Check individual workflow files for inline comments
4. Create an issue in the repository

## References

- [GitHub Actions Documentation](https://docs.github.com/en/actions)
- [GitHub Container Registry](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-container-registry)
- [Docker Build Push Action](https://github.com/docker/build-push-action)
- [Trivy Security Scanner](https://github.com/aquasecurity/trivy)
