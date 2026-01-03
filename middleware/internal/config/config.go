package config

import (
	"fmt"
	"time"

	"github.com/spf13/viper"
)

type Config struct {
    Server        ServerConfig
    Database      DatabaseConfig
    Redis         RedisConfig
    Backend       BackendConfig
    Auth          AuthConfig
    Observability ObservabilityConfig
    Extension     ExtensionConfig
}

type ServerConfig struct {
    Port         int
    ReadTimeout  int
    WriteTimeout int
    IdleTimeout  int
    Environment  string
}

type DatabaseConfig struct {
    Host            string
    Port            int
    User            string
    Password        string
    DBName          string
    SSLMode         string
    MaxOpenConns    int
    MaxIdleConns    int
    ConnMaxLifetime time.Duration
}

type RedisConfig struct {
    Host         string
    Port         int
    Password     string
    DB           int
    PoolSize     int
    MinIdleConns int
    CacheTTL     int
}

type BackendConfig struct {
    BaseURL    string
    Timeout    int
    MaxRetries int
}

type AuthConfig struct {
    JWTSecret     string
    JWTExpiry     int
    RefreshExpiry int
}

type ObservabilityConfig struct {
    MetricsPort   int
    LogLevel      string
    EnableTracing bool
}

type ExtensionConfig struct {
    MaxTimeout       int
    DefaultTimeout   int
    EnableShadowMode bool
}

func LoadConfig() (*Config, error) {
    // Set defaults first
    setDefaults()
    
    // Environment variables override - must be called first
    viper.AutomaticEnv()
    viper.SetEnvPrefix("") // No prefix, use exact env var names
    
    // Bind environment variables to config keys
    viper.BindEnv("database.host", "POSTGRES_HOST")
    viper.BindEnv("database.port", "POSTGRES_PORT")
    viper.BindEnv("database.user", "POSTGRES_USER")
    viper.BindEnv("database.password", "POSTGRES_PASSWORD")
    viper.BindEnv("database.dbname", "POSTGRES_DB")
    viper.BindEnv("redis.host", "REDIS_HOST")
    viper.BindEnv("redis.port", "REDIS_PORT")
    viper.BindEnv("backend.base_url", "BACKEND_BASE_URL")
    
    // Check for CONFIG_FILE environment variable
    configFile := viper.GetString("CONFIG_FILE")
    if configFile != "" {
        viper.SetConfigFile(configFile)
        if err := viper.ReadInConfig(); err != nil {
            return nil, fmt.Errorf("failed to read config file: %w", err)
        }
    } else {
        viper.SetConfigName("config")
        viper.SetConfigType("yaml")
        viper.AddConfigPath("./configs")
        viper.AddConfigPath("../configs")
        viper.AddConfigPath("../../configs")
        
        // Read config file if it exists, but don't fail if it doesn't
        viper.ReadInConfig()
    }

    var config Config
    if err := viper.Unmarshal(&config); err != nil {
        return nil, fmt.Errorf("failed to unmarshal config: %w", err)
    }

    return &config, nil
}

func setDefaults() {
    viper.SetDefault("server.port", 8080)
    viper.SetDefault("server.read_timeout", 15)
    viper.SetDefault("server.write_timeout", 15)
    viper.SetDefault("server.idle_timeout", 60)
    viper.SetDefault("server.environment", "production")
    
    viper.SetDefault("database.host", "localhost")
    viper.SetDefault("database.port", 5432)
    viper.SetDefault("database.sslmode", "disable")
    viper.SetDefault("database.max_open_conns", 25)
    viper.SetDefault("database.max_idle_conns", 5)
    viper.SetDefault("database.conn_max_lifetime", 300)
    
    viper.SetDefault("redis.port", 6379)
    viper.SetDefault("redis.db", 0)
    viper.SetDefault("redis.pool_size", 10)
    viper.SetDefault("redis.min_idle_conns", 2)
    viper.SetDefault("redis.cache_ttl", 300)
    
    viper.SetDefault("backend.timeout", 10)
    viper.SetDefault("backend.max_retries", 3)
    
    viper.SetDefault("auth.jwt_secret", "change-me-in-production")
    viper.SetDefault("auth.jwt_expiry", 3600)
    viper.SetDefault("auth.refresh_expiry", 86400)
    
    viper.SetDefault("observability.metrics_port", 9090)
    viper.SetDefault("observability.log_level", "info")
    viper.SetDefault("observability.enable_tracing", false)
    
    viper.SetDefault("extension.max_timeout", 10000)
    viper.SetDefault("extension.default_timeout", 5000)
    viper.SetDefault("extension.enable_shadow_mode", true)
}
