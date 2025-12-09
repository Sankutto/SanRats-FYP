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
    // Environment variables override - must be called first
    viper.AutomaticEnv()
    
    // Bind specific environment variables
    viper.BindEnv("database.host", "DB_HOST")
    viper.BindEnv("database.port", "DB_PORT")
    viper.BindEnv("redis.host", "REDIS_HOST")
    viper.BindEnv("redis.port", "REDIS_PORT")
    
    // Check for CONFIG_FILE environment variable
    configFile := viper.GetString("CONFIG_FILE")
    if configFile != "" {
        viper.SetConfigFile(configFile)
    } else {
        viper.SetConfigName("config")
        viper.SetConfigType("yaml")
        viper.AddConfigPath("./configs")
        viper.AddConfigPath("../configs")
        viper.AddConfigPath("../../configs")
    }

    if err := viper.ReadInConfig(); err != nil {
        return nil, fmt.Errorf("failed to read config file: %w", err)
    }

    var config Config
    if err := viper.Unmarshal(&config); err != nil {
        return nil, fmt.Errorf("failed to unmarshal config: %w", err)
    }

    return &config, nil
}
