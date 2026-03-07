package com.workflow.customengine.service;

import com.workflow.customengine.model.InjectionPolicy;
import com.workflow.customengine.model.ServiceRegistry;
import com.workflow.customengine.repository.InjectionPolicyRepository;
import com.workflow.customengine.repository.ServiceRegistryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PolicyDataInitializer implements CommandLineRunner {
    
    private final ServiceRegistryRepository serviceRepository;
    private final InjectionPolicyRepository policyRepository;
    
    @Override
    public void run(String... args) {
        log.info("🔧 Initializing Policy Service data...");
        
        // Skip if already initialized
        if (serviceRepository.count() > 0) {
            log.info("Service registry already populated, skipping initialization");
            return;
        }
        
        // Register services
        registerValidationService();
        registerFraudCheckService();
        registerRiskAssessmentService();
        registerComplianceCheckService();
        registerNotificationService();
        
        // Create example policies for tenant1
        createTenant1Policies();
        
        // Create example policies for tenant2
        createTenant2Policies();
        
        // Create policies for policy-driven workflow
        createPolicyDrivenWorkflowPolicies();
        
        log.info("✅ Policy Service initialization complete");
    }
    
    private void registerValidationService() {
        ServiceRegistry service = new ServiceRegistry();
        service.setServiceKey("validation-service");
        service.setServiceName("Validation Service");
        service.setEndpoint("http://validation-service:3001/api/v1/validate");
        service.setProtocol(ServiceRegistry.Protocol.REST);
        service.setMethod("POST");
        service.setDescription("Validates budget and approval requirements");
        serviceRepository.save(service);
        log.info("✅ Registered: validation-service");
    }
    
    private void registerFraudCheckService() {
        ServiceRegistry service = new ServiceRegistry();
        service.setServiceKey("fraud-check");
        service.setServiceName("Fraud Detection Service");
        service.setEndpoint("http://fraud-check:3003/check");
        service.setProtocol(ServiceRegistry.Protocol.REST);
        service.setMethod("POST");
        service.setDescription("AI-based fraud detection");
        serviceRepository.save(service);
        log.info("✅ Registered: fraud-check");
    }
    
    private void registerRiskAssessmentService() {
        ServiceRegistry service = new ServiceRegistry();
        service.setServiceKey("risk-assessment");
        service.setServiceName("Risk Assessment Service");
        service.setEndpoint("http://risk-assessment:3004/assess");
        service.setProtocol(ServiceRegistry.Protocol.REST);
        service.setMethod("POST");
        service.setDescription("Financial risk scoring");
        serviceRepository.save(service);
        log.info("✅ Registered: risk-assessment");
    }
    
    private void registerComplianceCheckService() {
        ServiceRegistry service = new ServiceRegistry();
        service.setServiceKey("compliance-check");
        service.setServiceName("Compliance Verification");
        service.setEndpoint("http://compliance-check:3005/verify");
        service.setProtocol(ServiceRegistry.Protocol.REST);
        service.setMethod("POST");
        service.setDescription("Regulatory compliance checks");
        serviceRepository.save(service);
        log.info("✅ Registered: compliance-check");
    }
    
    private void registerNotificationService() {
        ServiceRegistry service = new ServiceRegistry();
        service.setServiceKey("notification-service");
        service.setServiceName("Notification Service");
        service.setEndpoint("http://notification-service:3002/notify");
        service.setProtocol(ServiceRegistry.Protocol.REST);
        service.setMethod("POST");
        service.setDescription("Email/SMS notifications");
        serviceRepository.save(service);
        log.info("✅ Registered: notification-service");
    }
    
    private void createTenant1Policies() {
        // Tenant1: Standard workflow - only validation + notification
        
        InjectionPolicy validationPolicy = new InjectionPolicy();
        validationPolicy.setTenantId("tenant_001");
        validationPolicy.setProcessKey("eventDrivenApprovalProcess");
        validationPolicy.setActivityId("publishValidationRequest_id");
        validationPolicy.setInjectionPoint(InjectionPolicy.InjectionPoint.BEFORE);
        validationPolicy.setServiceKey("validation-service");
        validationPolicy.setServiceName("Budget Validation");
        validationPolicy.setPriority(1);
        validationPolicy.setAsync(false);
        validationPolicy.setCreatedBy("system");
        policyRepository.save(validationPolicy);
        
        log.info("✅ Created policy: tenant1 -> validation-service");
    }
    
    private void createTenant2Policies() {
        // Tenant2: Enhanced workflow - fraud check + risk assessment + compliance
        
        // 1. Fraud check before validation (high priority)
        InjectionPolicy fraudPolicy = new InjectionPolicy();
        fraudPolicy.setTenantId("tenant_002");
        fraudPolicy.setProcessKey("eventDrivenApprovalProcess");
        fraudPolicy.setActivityId("publishValidationRequest_id");
        fraudPolicy.setInjectionPoint(InjectionPolicy.InjectionPoint.BEFORE);
        fraudPolicy.setServiceKey("fraud-check");
        fraudPolicy.setServiceName("Fraud Detection");
        fraudPolicy.setPriority(1); // Execute first
        fraudPolicy.setCondition("${amount > 5000}"); // Only for amounts > 5000
        fraudPolicy.setAsync(false);
        fraudPolicy.setCreatedBy("system");
        policyRepository.save(fraudPolicy);
        
        // 2. Risk assessment before validation
        InjectionPolicy riskPolicy = new InjectionPolicy();
        riskPolicy.setTenantId("tenant_002");
        riskPolicy.setProcessKey("eventDrivenApprovalProcess");
        riskPolicy.setActivityId("publishValidationRequest_id");
        riskPolicy.setInjectionPoint(InjectionPolicy.InjectionPoint.BEFORE);
        riskPolicy.setServiceKey("risk-assessment");
        riskPolicy.setServiceName("Risk Scoring");
        riskPolicy.setPriority(2); // Execute second
        riskPolicy.setAsync(false);
        riskPolicy.setCreatedBy("system");
        policyRepository.save(riskPolicy);
        
        // 3. Compliance check before validation
        InjectionPolicy compliancePolicy = new InjectionPolicy();
        compliancePolicy.setTenantId("tenant_002");
        compliancePolicy.setProcessKey("eventDrivenApprovalProcess");
        compliancePolicy.setActivityId("publishValidationRequest_id");
        compliancePolicy.setInjectionPoint(InjectionPolicy.InjectionPoint.BEFORE);
        compliancePolicy.setServiceKey("compliance-check");
        compliancePolicy.setServiceName("Compliance Verification");
        compliancePolicy.setPriority(3); // Execute third
        compliancePolicy.setCondition("${amount > 10000}"); // Only for high-value requests
        compliancePolicy.setAsync(false);
        compliancePolicy.setCreatedBy("system");
        policyRepository.save(compliancePolicy);
        
        // 4. Enhanced notification after approval decision
        InjectionPolicy notificationPolicy = new InjectionPolicy();
        notificationPolicy.setTenantId("tenant_002");
        notificationPolicy.setProcessKey("eventDrivenApprovalProcess");
        notificationPolicy.setActivityId("checkApprovalDecision_id");
        notificationPolicy.setInjectionPoint(InjectionPolicy.InjectionPoint.AFTER);
        notificationPolicy.setServiceKey("notification-service");
        notificationPolicy.setServiceName("Enhanced Notifications");
        notificationPolicy.setPriority(1);
        notificationPolicy.setAsync(true); // Fire and forget
        notificationPolicy.setCreatedBy("system");
        policyRepository.save(notificationPolicy);
        
        log.info("✅ Created 4 policies for tenant2: fraud, risk, compliance, notification");
    }
    
    private void createPolicyDrivenWorkflowPolicies() {
        // Policy-driven workflow - same BPMN, different services per tenant
        
        // Tenant1: validation-service only
        InjectionPolicy t1ValidationPolicy = new InjectionPolicy();
        t1ValidationPolicy.setTenantId("tenant_001");
        t1ValidationPolicy.setProcessKey("policyDrivenApproval");
        t1ValidationPolicy.setActivityId("preValidation");
        t1ValidationPolicy.setInjectionPoint(InjectionPolicy.InjectionPoint.BEFORE);
        t1ValidationPolicy.setServiceKey("validation-service");
        t1ValidationPolicy.setServiceName("Validation Service");
        t1ValidationPolicy.setPriority(1);
        t1ValidationPolicy.setAsync(false);
        t1ValidationPolicy.setCreatedBy("system");
        policyRepository.save(t1ValidationPolicy);
        
        // Tenant2: fraud-check + risk-assessment
        InjectionPolicy t2FraudPolicy = new InjectionPolicy();
        t2FraudPolicy.setTenantId("tenant_002");
        t2FraudPolicy.setProcessKey("policyDrivenApproval");
        t2FraudPolicy.setActivityId("preValidation");
        t2FraudPolicy.setInjectionPoint(InjectionPolicy.InjectionPoint.BEFORE);
        t2FraudPolicy.setServiceKey("fraud-check");
        t2FraudPolicy.setServiceName("Fraud Check Service");
        t2FraudPolicy.setPriority(1);
        t2FraudPolicy.setAsync(false);
        t2FraudPolicy.setCreatedBy("system");
        policyRepository.save(t2FraudPolicy);
        
        InjectionPolicy t2RiskPolicy = new InjectionPolicy();
        t2RiskPolicy.setTenantId("tenant_002");
        t2RiskPolicy.setProcessKey("policyDrivenApproval");
        t2RiskPolicy.setActivityId("preValidation");
        t2RiskPolicy.setInjectionPoint(InjectionPolicy.InjectionPoint.BEFORE);
        t2RiskPolicy.setServiceKey("risk-assessment");
        t2RiskPolicy.setServiceName("Risk Assessment Service");
        t2RiskPolicy.setPriority(2);
        t2RiskPolicy.setAsync(false);
        t2RiskPolicy.setCreatedBy("system");
        policyRepository.save(t2RiskPolicy);
        
        log.info("✅ Created policyDrivenApproval policies: tenant1 (1 policy), tenant2 (2 policies)");
    }
}
