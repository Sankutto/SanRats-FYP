# Multi-stage Dockerfile for SanRats Frontend Packages
# Usage: docker build --build-arg PACKAGE=shell .
#        docker build --build-arg PACKAGE=remote-tech-onboarding .

# Build stage
FROM node:20-alpine AS builder

ARG PACKAGE=shell
WORKDIR /app

# Copy shared packages first (dependencies for all packages)
COPY shared/types/ shared/types/
COPY shared/utils/ shared/utils/

# Copy target package
COPY packages/${PACKAGE}/ packages/${PACKAGE}/

# Install dependencies and build
WORKDIR /app/packages/${PACKAGE}
RUN npm install --legacy-peer-deps
RUN npm run build

# Serve stage
FROM nginx:alpine

ARG PACKAGE=shell

# Copy built files
COPY --from=builder /app/packages/${PACKAGE}/dist /usr/share/nginx/html

# Copy nginx config
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
