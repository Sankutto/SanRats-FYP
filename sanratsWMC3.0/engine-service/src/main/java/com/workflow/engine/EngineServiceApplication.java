package com.workflow.engine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main entry point for Workflow Engine Service.
 * 
 * This application provides:
 * - BPMN workflow execution using Flowable
 * - Multi-tenant logical isolation
 * - REST APIs for workflow deployment and management
 */
@SpringBootApplication
public class EngineServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EngineServiceApplication.class, args);
    }
}
