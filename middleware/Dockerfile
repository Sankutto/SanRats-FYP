# Build stage
FROM golang:1.25.3-alpine AS builder

WORKDIR /app

# Install dependencies
COPY go.mod go.sum ./
RUN go mod download

# Copy source code
COPY . .

# Build binary
RUN CGO_ENABLED=0 GOOS=linux go build -a -installsuffix cgo -o middleware ./cmd/server

# Runtime stage
FROM alpine:latest

RUN apk --no-cache add ca-certificates

WORKDIR /root/

# Copy binary from builder
COPY --from=builder /app/middleware .
COPY --from=builder /app/configs ./configs
COPY --from=builder /app/docs ./docs
COPY --from=builder /app/api ./api

EXPOSE 8080

CMD ["./middleware"]