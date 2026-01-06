package logger

import (
	"os"
	"path/filepath"

	"go.uber.org/zap"
	"go.uber.org/zap/zapcore"
	"gopkg.in/natefinch/lumberjack.v2"
)

var log *zap.Logger

func init() {
	// Initialize with a noop logger by default
	log = zap.NewNop()
}

func InitLogger() error {
	return InitLoggerWithOptions(false)
}

func InitLoggerWithOptions(enableFileLogging bool) error {
	config := zap.NewProductionConfig()
	config.EncoderConfig.TimeKey = "timestamp"
	config.EncoderConfig.EncodeTime = zapcore.ISO8601TimeEncoder
	config.EncoderConfig.MessageKey = "message"
	config.EncoderConfig.LevelKey = "level"
	config.EncoderConfig.CallerKey = "caller"
	config.EncoderConfig.StacktraceKey = "stacktrace"

	// Enable caller information for better debugging
	config.DisableCaller = false
	config.DisableStacktrace = false

	// Set log level based on environment
	logLevel := os.Getenv("LOG_LEVEL")
	if logLevel == "" {
		logLevel = "info"
	}
	switch logLevel {
	case "debug":
		config.Level = zap.NewAtomicLevelAt(zapcore.DebugLevel)
	case "warn":
		config.Level = zap.NewAtomicLevelAt(zapcore.WarnLevel)
	case "error":
		config.Level = zap.NewAtomicLevelAt(zapcore.ErrorLevel)
	default:
		config.Level = zap.NewAtomicLevelAt(zapcore.InfoLevel)
	}

	var err error

	if enableFileLogging {
		// Create logs directory if it doesn't exist
		logsDir := "./logs"
		if err := os.MkdirAll(logsDir, 0755); err != nil {
			return err
		}

		// Configure file output with rotation
		fileWriter := zapcore.AddSync(&lumberjack.Logger{
			Filename:   filepath.Join(logsDir, "middleware.log"),
			MaxSize:    100, // megabytes
			MaxBackups: 10,
			MaxAge:     30, // days
			Compress:   true,
		})

		// Rejection logs with rotation
		rejectionWriter := zapcore.AddSync(&lumberjack.Logger{
			Filename:   filepath.Join(logsDir, "rejections.log"),
			MaxSize:    50,
			MaxBackups: 20,
			MaxAge:     60,
			Compress:   true,
		})

		// Console output
		consoleWriter := zapcore.AddSync(os.Stdout)

		// Create encoder
		encoder := zapcore.NewJSONEncoder(config.EncoderConfig)

		// Multi-writer core: write to console and files
		core := zapcore.NewTee(
			zapcore.NewCore(encoder, consoleWriter, config.Level),
			zapcore.NewCore(encoder, fileWriter, config.Level),
			// Rejection-specific writer (warn and above)
			zapcore.NewCore(encoder, rejectionWriter, zap.NewAtomicLevelAt(zapcore.WarnLevel)),
		)

		log = zap.New(core, zap.AddCaller(), zap.AddStacktrace(zapcore.ErrorLevel))
	} else {
		// Console-only logging for Docker environments
		log, err = config.Build(zap.AddCaller(), zap.AddStacktrace(zapcore.ErrorLevel))
		if err != nil {
			return err
		}
	}

	return nil
}

func Info(msg string, fields ...interface{}) {
    log.Sugar().Infow(msg, fields...)
}

func Error(msg string, fields ...interface{}) {
    log.Sugar().Errorw(msg, fields...)
}

func Fatal(msg string, fields ...interface{}) {
    log.Sugar().Fatalw(msg, fields...)
}

func Debug(msg string, fields ...interface{}) {
    log.Sugar().Debugw(msg, fields...)
}

func Warn(msg string, fields ...interface{}) {
    log.Sugar().Warnw(msg, fields...)
}

func Sync() {
    _ = log.Sync()
}

// GetLogger returns the global logger instance
func GetLogger() *zap.Logger {
	return log
}
