package com.workflow.engine.entity;

public enum UserRole {
    SUPER_ADMIN,   // Platform administrator
    TENANT_ADMIN,  // Tenant administrator (can deploy workflows)
    TENANT_USER    // Regular user (can complete tasks)
}
