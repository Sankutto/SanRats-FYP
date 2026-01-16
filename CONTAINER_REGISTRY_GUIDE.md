# GitHub Container Registry Quick Reference

## 📦 Published Images

Your SanRats platform images are published to GitHub Container Registry (GHCR):

| Service | Image URL | Description |
|---------|-----------|-------------|
| Middleware | `ghcr.io/sankutto/sanrats-middleware` | Go-based API gateway and policy engine |
| Admin Frontend | `ghcr.io/sankutto/sanrats-admin` | React/Vue admin interface |
| Backend Services | `ghcr.io/sankutto/sanrats-backend` | Spring Boot microservices |

## 🚀 Quick Start

### Pull and Run Images

```bash
# 1. Login to GHCR
echo $GITHUB_TOKEN | docker login ghcr.io -u YOUR_USERNAME --password-stdin

# 2. Pull latest images
docker pull ghcr.io/sankutto/sanrats-middleware:latest
docker pull ghcr.io/sankutto/sanrats-admin:latest
docker pull ghcr.io/sankutto/sanrats-backend:latest

# 3. Run with docker-compose (update your docker-compose.yml first)
docker-compose up -d
```

### Using Helper Scripts

**Linux/Mac:**
```bash
# Make script executable
chmod +x scripts/manage-images.sh

# Login
./scripts/manage-images.sh login

# Pull all images (latest)
./scripts/manage-images.sh pull latest

# Pull specific version
./scripts/manage-images.sh pull v1.0.0

# Pull specific services
./scripts/manage-images.sh pull latest middleware,admin
```

**Windows:**
```cmd
REM Pull all images (latest)
scripts\manage-images.bat pull latest

REM Pull specific version
scripts\manage-images.bat pull v1.0.0

REM Pull specific services
scripts\manage-images.bat pull latest middleware
```

## 🏷️ Available Tags

### Standard Tags
- `latest` - Latest build from main branch
- `main` - Latest from main branch
- `develop` - Latest from develop branch
- `v1.0.0`, `v1.0.1`, etc. - Semantic version releases
- `1.0`, `1` - Major and minor version tags
- `main-abc1234` - Branch with commit SHA
- `pr-42` - Pull request builds

### Pull Specific Versions

```bash
# Latest stable
docker pull ghcr.io/sankutto/sanrats-middleware:latest

# Specific version
docker pull ghcr.io/sankutto/sanrats-middleware:v1.0.0

# Development version
docker pull ghcr.io/sankutto/sanrats-middleware:develop

# Specific commit
docker pull ghcr.io/sankutto/sanrats-middleware:main-abc1234
```

## 🔄 Updating Your Docker Compose

Update `docker-compose.yml` to use GHCR images:

```yaml
services:
  middleware:
    image: ghcr.io/sankutto/sanrats-middleware:latest
    # Remove build section
    # build: ./middleware
    ports:
      - "8080:8080"
    environment:
      # ... your config

  admin:
    image: ghcr.io/sankutto/sanrats-admin:latest
    ports:
      - "3000:80"

  backend:
    image: ghcr.io/sankutto/sanrats-backend:latest
    ports:
      - "9090:9090"
```

Then run:
```bash
docker-compose pull  # Pull latest images
docker-compose up -d  # Start services
```

## 🔐 Authentication

### Using GitHub Token

```bash
# Create a personal access token with 'read:packages' scope
# https://github.com/settings/tokens

# Login
echo YOUR_TOKEN | docker login ghcr.io -u YOUR_USERNAME --password-stdin
```

### Using GitHub CLI

```bash
# Install GitHub CLI: https://cli.github.com/

# Login
gh auth login

# Use token for Docker
gh auth token | docker login ghcr.io -u YOUR_USERNAME --password-stdin
```

### In CI/CD

GitHub Actions automatically provides `GITHUB_TOKEN`:

```yaml
- name: Login to GHCR
  uses: docker/login-action@v3
  with:
    registry: ghcr.io
    username: ${{ github.actor }}
    password: ${{ secrets.GITHUB_TOKEN }}
```

## 📊 Triggering Builds

### Via GitHub Actions UI
1. Go to: https://github.com/Sankutto/SanRats-FYP/actions
2. Select "Build and Push Docker Images"
3. Click "Run workflow"
4. Select branch and services to build
5. Click "Run workflow"

### Via GitHub CLI

```bash
# Build all services
gh workflow run docker-publish.yml

# Build specific services
gh workflow run docker-publish.yml -f services=middleware,admin

# View running workflows
gh run list --workflow=docker-publish.yml

# Watch a specific run
gh run watch <run-id>
```

### Via Helper Script

```bash
# Trigger build for all services
./scripts/manage-images.sh trigger

# Trigger build for specific services
./scripts/manage-images.sh trigger middleware,admin
```

## 🔍 Inspecting Images

### View Image Details

```bash
# Using Docker
docker image inspect ghcr.io/sankutto/sanrats-middleware:latest

# Using helper script
./scripts/manage-images.sh info middleware latest

# View layers
docker history ghcr.io/sankutto/sanrats-middleware:latest
```

### Check Image Size

```bash
docker images ghcr.io/sankutto/sanrats-*
```

### View Image Labels

```bash
docker image inspect ghcr.io/sankutto/sanrats-middleware:latest \
  --format='{{json .Config.Labels}}' | jq
```

## 🧹 Cleanup

### Remove Old Local Images

```bash
# Using helper script
./scripts/manage-images.sh cleanup

# Manual cleanup
docker images | grep sanrats | awk '{print $1":"$2}' | xargs docker rmi

# Remove dangling images
docker image prune -f

# Remove all unused images
docker image prune -a -f
```

### Remove Remote Packages

1. Go to: https://github.com/Sankutto?tab=packages
2. Select the package
3. Click "Package settings"
4. Scroll to "Danger Zone"
5. Delete specific versions or entire package

## 🏗️ Building Images Locally

If you need to build images locally:

```bash
# Build all services
docker-compose build

# Build specific service
docker-compose build middleware

# Build with no cache
docker-compose build --no-cache middleware

# Tag for GHCR (for testing)
docker tag sanrats-middleware:latest ghcr.io/sankutto/sanrats-middleware:test
```

## 🔒 Security

### Vulnerability Scanning

Images are automatically scanned with Trivy. View results:
1. Go to: https://github.com/Sankutto/SanRats-FYP/security/code-scanning
2. Filter by "trivy-middleware", "trivy-admin", or "trivy-backend"

### Manual Scanning

```bash
# Install Trivy
# Mac: brew install aquasecurity/trivy/trivy
# Linux: See https://aquasecurity.github.io/trivy/

# Scan an image
trivy image ghcr.io/sankutto/sanrats-middleware:latest

# Scan with specific severity
trivy image --severity HIGH,CRITICAL ghcr.io/sankutto/sanrats-middleware:latest

# Generate report
trivy image --format json -o report.json ghcr.io/sankutto/sanrats-middleware:latest
```

## 📈 Monitoring

### View Package Statistics

```bash
# Using GitHub CLI
gh api /user/packages/container/sanrats-middleware/versions

# View download stats (requires additional permissions)
gh api /users/sankutto/packages/container/sanrats-middleware
```

### Image Disk Usage

```bash
# Total size of all images
docker system df

# Detailed view
docker system df -v | grep sanrats
```

## 🆘 Troubleshooting

### Issue: Authentication Failed

**Solution:**
```bash
# Regenerate token with correct permissions (read:packages, write:packages)
# Re-login
gh auth logout
gh auth login
```

### Issue: Image Not Found

**Solution:**
```bash
# Check if package exists
gh api /users/sankutto/packages/container/sanrats-middleware

# Check if logged in
docker info | grep Username

# Try pulling with full path
docker pull ghcr.io/sankutto/sanrats-middleware:latest
```

### Issue: Rate Limited

**Solution:**
```bash
# Login to increase rate limits
docker login ghcr.io

# Check rate limit status
curl -H "Authorization: token $GITHUB_TOKEN" \
  https://api.github.com/rate_limit
```

### Issue: Old Images

**Solution:**
```bash
# Pull fresh images
docker-compose pull

# Or force recreate
docker-compose up -d --force-recreate
```

## 📚 Additional Resources

- [GitHub Container Registry Docs](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-container-registry)
- [GitHub Actions Workflows](.github/workflows/README.md)
- [Docker Compose Documentation](https://docs.docker.com/compose/)
- [Trivy Documentation](https://aquasecurity.github.io/trivy/)

## 🔄 Best Practices

1. **Always use specific tags in production** - Don't use `latest` in production
2. **Pull images before starting** - Use `docker-compose pull` before `up`
3. **Regular updates** - Keep images updated for security patches
4. **Monitor disk space** - Clean up old images regularly
5. **Use multi-stage builds** - Optimize image sizes (already configured)
6. **Scan for vulnerabilities** - Review security scan results regularly
7. **Version your releases** - Use semantic versioning (v1.0.0, v1.0.1, etc.)
8. **Document breaking changes** - In release notes when updating major versions

## 📝 Notes

- Images are built automatically on pushes to `main` and `develop` branches
- Pull requests also build images (tagged as `pr-<number>`)
- Tags starting with `v` trigger release builds with multiple tags
- All images support both `linux/amd64` and `linux/arm64` architectures
- Build cache is used to speed up subsequent builds
- Images expire based on GitHub's retention policies (configure in repository settings)
