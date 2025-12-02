package gateway

import (
	"fmt"
	"net/http"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"
	"go.uber.org/zap"
)

// JWTClaims represents the JWT token claims
type JWTClaims struct {
	UserID string `json:"user_id"`
	Email  string `json:"email"`
	Role   string `json:"role"`
	jwt.RegisteredClaims
}

// AuthConfig holds authentication configuration
type AuthConfig struct {
	JWTSecret     string
	TokenDuration time.Duration
}

// AdminAuthMiddleware validates JWT tokens for admin routes
func AdminAuthMiddleware(jwtSecret string, logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		// Extract token from Authorization header
		authHeader := c.GetHeader("Authorization")
		if authHeader == "" {
			logger.Warn("Missing authorization header",
				zap.String("path", c.Request.URL.Path),
				zap.String("ip", c.ClientIP()),
			)
			c.JSON(http.StatusUnauthorized, gin.H{
				"error":   "missing_token",
				"message": "Authorization header is required",
			})
			c.Abort()
			return
		}

		// Extract Bearer token
		parts := strings.SplitN(authHeader, " ", 2)
		if len(parts) != 2 || parts[0] != "Bearer" {
			logger.Warn("Invalid authorization header format",
				zap.String("header", authHeader),
			)
			c.JSON(http.StatusUnauthorized, gin.H{
				"error":   "invalid_token_format",
				"message": "Authorization header must be in format: Bearer <token>",
			})
			c.Abort()
			return
		}

		tokenString := parts[1]

		// Parse and validate JWT
		token, err := jwt.ParseWithClaims(tokenString, &JWTClaims{}, func(token *jwt.Token) (interface{}, error) {
			// Validate signing method
			if _, ok := token.Method.(*jwt.SigningMethodHMAC); !ok {
				return nil, fmt.Errorf("unexpected signing method: %v", token.Header["alg"])
			}
			return []byte(jwtSecret), nil
		})

		if err != nil {
			logger.Warn("JWT validation failed",
				zap.Error(err),
				zap.String("ip", c.ClientIP()),
			)
			c.JSON(http.StatusUnauthorized, gin.H{
				"error":   "invalid_token",
				"message": "Token validation failed",
				"details": err.Error(),
			})
			c.Abort()
			return
		}

		// Extract claims
		claims, ok := token.Claims.(*JWTClaims)
		if !ok || !token.Valid {
			logger.Warn("Invalid JWT claims")
			c.JSON(http.StatusUnauthorized, gin.H{
				"error":   "invalid_claims",
				"message": "Token claims are invalid",
			})
			c.Abort()
			return
		}

		// Check token expiration
		if time.Now().Unix() > claims.ExpiresAt.Unix() {
			logger.Warn("Expired token",
				zap.String("user_id", claims.UserID),
				zap.Time("expired_at", claims.ExpiresAt.Time),
			)
			c.JSON(http.StatusUnauthorized, gin.H{
				"error":   "token_expired",
				"message": "Token has expired",
			})
			c.Abort()
			return
		}

		// Set user information in context
		c.Set("user_id", claims.UserID)
		c.Set("email", claims.Email)
		c.Set("role", claims.Role)
		c.Set("authenticated", true)

		logger.Debug("User authenticated successfully",
			zap.String("user_id", claims.UserID),
			zap.String("email", claims.Email),
			zap.String("role", claims.Role),
		)

		c.Next()
	}
}

// RequireAdminRole restricts access to admin and policy_manager roles only
func RequireAdminRole(logger *zap.Logger) gin.HandlerFunc {
	return func(c *gin.Context) {
		role, exists := c.Get("role")
		if !exists {
			logger.Error("Role not found in context - authentication middleware may not be configured")
			c.JSON(http.StatusInternalServerError, gin.H{
				"error":   "configuration_error",
				"message": "Authentication not properly configured",
			})
			c.Abort()
			return
		}

		roleStr, ok := role.(string)
		if !ok {
			logger.Error("Invalid role type in context")
			c.JSON(http.StatusInternalServerError, gin.H{
				"error":   "invalid_role_type",
				"message": "Role information is corrupted",
			})
			c.Abort()
			return
		}

		// Check if user has required role
		allowedRoles := []string{"admin", "policy_manager"}
		hasAccess := false
		for _, allowedRole := range allowedRoles {
			if roleStr == allowedRole {
				hasAccess = true
				break
			}
		}

		if !hasAccess {
			userID := c.GetString("user_id")
			logger.Warn("Access denied - insufficient permissions",
				zap.String("user_id", userID),
				zap.String("role", roleStr),
				zap.String("path", c.Request.URL.Path),
				zap.String("ip", c.ClientIP()),
			)
			c.JSON(http.StatusForbidden, gin.H{
				"error":   "insufficient_permissions",
				"message": "Policy management requires admin or policy_manager role",
				"details": map[string]interface{}{
					"your_role":      roleStr,
					"required_roles": allowedRoles,
				},
			})
			c.Abort()
			return
		}

		logger.Debug("Admin access granted",
			zap.String("user_id", c.GetString("user_id")),
			zap.String("role", roleStr),
			zap.String("path", c.Request.URL.Path),
		)

		c.Next()
	}
}

// GenerateJWT generates a JWT token for testing/development
// Note: In production, this should be handled by a separate auth service
func GenerateJWT(userID, email, role, secret string, duration time.Duration) (string, error) {
	claims := JWTClaims{
		UserID: userID,
		Email:  email,
		Role:   role,
		RegisteredClaims: jwt.RegisteredClaims{
			ExpiresAt: jwt.NewNumericDate(time.Now().Add(duration)),
			IssuedAt:  jwt.NewNumericDate(time.Now()),
			NotBefore: jwt.NewNumericDate(time.Now()),
			Issuer:    "sanrats-middleware",
		},
	}

	token := jwt.NewWithClaims(jwt.SigningMethodHS256, claims)
	tokenString, err := token.SignedString([]byte(secret))
	if err != nil {
		return "", fmt.Errorf("failed to sign token: %w", err)
	}

	return tokenString, nil
}
