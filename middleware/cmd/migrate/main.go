package main

import (
	"fmt"
	"log"
	"os"

	"gorm.io/driver/postgres"
	"gorm.io/gorm"
)

func main() {
	dsn := "host=localhost user=test password=test dbname=testdb port=5432 sslmode=disable"
	db, err := gorm.Open(postgres.Open(dsn), &gorm.Config{})
	if err != nil {
		log.Fatal("Failed to connect to database:", err)
	}

	sqlFile := "scripts/migrations/016_create_routes_table.sql"
	sqlBytes, err := os.ReadFile(sqlFile)
	if err != nil {
		log.Fatal("Failed to read SQL file:", err)
	}

	err = db.Exec(string(sqlBytes)).Error
	if err != nil {
		log.Fatal("Failed to execute migration:", err)
	}

	fmt.Println("Migration 016_create_routes_table.sql executed successfully!")
}
