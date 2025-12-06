package main

import (
	"fmt"
	"log"
	"net/http"
	"time"

	"github.com/gin-gonic/gin"
)

func main() {
	gin.SetMode(gin.ReleaseMode)
	r := gin.Default()

	// Mock Users API
	r.GET("/users", func(c *gin.Context) {
		users := []map[string]interface{}{
			{"id": 1, "name": "John Doe", "email": "john@example.com"},
			{"id": 2, "name": "Jane Smith", "email": "jane@example.com"},
			{"id": 3, "name": "Bob Johnson", "email": "bob@example.com"},
		}
		c.JSON(http.StatusOK, gin.H{
			"data": users,
			"total": len(users),
			"timestamp": time.Now(),
		})
	})

	r.GET("/users/:id", func(c *gin.Context) {
		id := c.Param("id")
		c.JSON(http.StatusOK, gin.H{
			"id": id,
			"name": "User " + id,
			"email": fmt.Sprintf("user%s@example.com", id),
			"created_at": time.Now().Add(-24 * time.Hour),
		})
	})

	r.POST("/users", func(c *gin.Context) {
		var body map[string]interface{}
		if err := c.BindJSON(&body); err != nil {
			c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
			return
		}
		body["id"] = time.Now().Unix()
		body["created_at"] = time.Now()
		c.JSON(http.StatusCreated, gin.H{
			"message": "User created successfully",
			"data": body,
		})
	})

	// Mock Products API
	r.GET("/products", func(c *gin.Context) {
		products := []map[string]interface{}{
			{"id": 1, "name": "Product A", "price": 99.99},
			{"id": 2, "name": "Product B", "price": 149.99},
			{"id": 3, "name": "Product C", "price": 199.99},
		}
		c.JSON(http.StatusOK, gin.H{
			"data": products,
			"total": len(products),
		})
	})

	// Mock Orders API
	r.GET("/orders", func(c *gin.Context) {
		orders := []map[string]interface{}{
			{"id": 1, "user_id": 1, "total": 299.97, "status": "completed"},
			{"id": 2, "user_id": 2, "total": 149.99, "status": "pending"},
		}
		c.JSON(http.StatusOK, gin.H{
			"data": orders,
			"total": len(orders),
		})
	})

	// Health check
	r.GET("/health", func(c *gin.Context) {
		c.JSON(http.StatusOK, gin.H{
			"status": "healthy",
			"service": "mock-backend",
			"timestamp": time.Now(),
		})
	})

	// Generic catch-all for other endpoints
	r.NoRoute(func(c *gin.Context) {
		c.JSON(http.StatusOK, gin.H{
			"message": "Mock endpoint response",
			"path": c.Request.URL.Path,
			"method": c.Request.Method,
			"headers": c.Request.Header,
			"timestamp": time.Now(),
		})
	})

	port := 8081
	log.Printf("🚀 Mock Backend Server starting on port %d", port)
	log.Printf("   Available endpoints:")
	log.Printf("   - GET  http://localhost:%d/users", port)
	log.Printf("   - GET  http://localhost:%d/users/:id", port)
	log.Printf("   - POST http://localhost:%d/users", port)
	log.Printf("   - GET  http://localhost:%d/products", port)
	log.Printf("   - GET  http://localhost:%d/orders", port)
	log.Printf("   - GET  http://localhost:%d/health", port)
	
	if err := r.Run(fmt.Sprintf(":%d", port)); err != nil {
		log.Fatal("Failed to start mock backend:", err)
	}
}
