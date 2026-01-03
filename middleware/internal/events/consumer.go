package events

import (
	"context"
	"encoding/json"
	"fmt"
	"time"

	"github.com/go-redis/redis/v8"
	"go.uber.org/zap"
)

// EventType represents the type of event
type EventType string

const (
	EventTypeTenantCreated EventType = "tenant.created"
	EventTypeTenantUpdated EventType = "tenant.updated"
	EventTypeTenantDeleted EventType = "tenant.deleted"
)

// TenantEvent represents a tenant-related event
type TenantEvent struct {
	EventType         EventType              `json:"event_type"`
	TenantID          string                 `json:"tenant_id"`
	TenantName        string                 `json:"tenant_name"`
	CustomizationKey  string                 `json:"customization_key"`
	Status            string                 `json:"status"`
	Tier              string                 `json:"tier"`
	Industry          string                 `json:"industry"`
	Config            map[string]interface{} `json:"config"`
	Timestamp         time.Time              `json:"timestamp"`
	PerformedBy       string                 `json:"performed_by"`
}

// EventConsumer handles consuming events from Redis Pub/Sub
type EventConsumer struct {
	redisClient *redis.Client
	logger      *zap.Logger
	handlers    map[EventType][]EventHandler
}

// EventHandler is a function that handles an event
type EventHandler func(ctx context.Context, event TenantEvent) error

// NewEventConsumer creates a new event consumer
func NewEventConsumer(redisClient *redis.Client, logger *zap.Logger) *EventConsumer {
	return &EventConsumer{
		redisClient: redisClient,
		logger:      logger,
		handlers:    make(map[EventType][]EventHandler),
	}
}

// RegisterHandler registers an event handler for a specific event type
func (ec *EventConsumer) RegisterHandler(eventType EventType, handler EventHandler) {
	ec.handlers[eventType] = append(ec.handlers[eventType], handler)
	ec.logger.Info("Registered event handler", zap.String("event_type", string(eventType)))
}

// Start starts consuming events from Redis Pub/Sub
func (ec *EventConsumer) Start(ctx context.Context, channel string) error {
	pubsub := ec.redisClient.Subscribe(ctx, channel)
	defer pubsub.Close()

	// Wait for subscription to be confirmed
	_, err := pubsub.Receive(ctx)
	if err != nil {
		return fmt.Errorf("failed to subscribe to channel %s: %w", channel, err)
	}

	ec.logger.Info("Started consuming events", zap.String("channel", channel))

	// Start consuming messages
	ch := pubsub.Channel()
	for {
		select {
		case <-ctx.Done():
			ec.logger.Info("Stopping event consumer")
			return ctx.Err()
		case msg := <-ch:
			if msg == nil {
				continue
			}
			ec.handleMessage(ctx, msg)
		}
	}
}

// handleMessage processes a single message
func (ec *EventConsumer) handleMessage(ctx context.Context, msg *redis.Message) {
	var event TenantEvent
	if err := json.Unmarshal([]byte(msg.Payload), &event); err != nil {
		ec.logger.Error("Failed to unmarshal event",
			zap.Error(err),
			zap.String("payload", msg.Payload))
		return
	}

	ec.logger.Info("Received event",
		zap.String("event_type", string(event.EventType)),
		zap.String("tenant_id", event.TenantID),
		zap.String("customization_key", event.CustomizationKey))

	// Execute all handlers for this event type
	handlers, exists := ec.handlers[event.EventType]
	if !exists || len(handlers) == 0 {
		ec.logger.Warn("No handlers registered for event type",
			zap.String("event_type", string(event.EventType)))
		return
	}

	for _, handler := range handlers {
		if err := handler(ctx, event); err != nil {
			ec.logger.Error("Event handler failed",
				zap.Error(err),
				zap.String("event_type", string(event.EventType)),
				zap.String("tenant_id", event.TenantID))
			// Continue processing other handlers
		}
	}
}
