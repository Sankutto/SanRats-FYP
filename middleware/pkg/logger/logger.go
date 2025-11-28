package logger

import (
	"go.uber.org/zap"
	"go.uber.org/zap/zapcore"
)

var log *zap.Logger

func init() {
	// Initialize with a noop logger by default
	log = zap.NewNop()
}

func InitLogger() error {
	config := zap.NewProductionConfig()
	config.EncoderConfig.TimeKey = "timestamp"
	config.EncoderConfig.EncodeTime = zapcore.ISO8601TimeEncoder

	var err error
	log, err = config.Build()
	if err != nil {
		return err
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
