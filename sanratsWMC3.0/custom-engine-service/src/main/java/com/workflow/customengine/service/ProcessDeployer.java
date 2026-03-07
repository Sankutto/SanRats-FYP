package com.workflow.customengine.service;

import com.workflow.customengine.model.ActivityDefinition;
import com.workflow.customengine.model.ProcessDefinition;
import com.workflow.customengine.repository.ActivityDefinitionRepository;
import com.workflow.customengine.repository.ProcessDefinitionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProcessDeployer implements CommandLineRunner {
    
    private final ProcessDefinitionRepository processDefRepository;
    private final ActivityDefinitionRepository activityDefRepository;
    
    @Override
    @Transactional
    public void run(String... args) {
        // Check if process already deployed (check both "*" for all tenants and "system")
        if (processDefRepository.findByProcessKeyAndTenantIdAndActiveTrue("eventDrivenApprovalProcess", "*").isPresent() ||
            processDefRepository.findByProcessKeyAndTenantIdAndActiveTrue("eventDrivenApprovalProcess", "system").isPresent()) {
            log.info("Process already deployed, skipping...");
            return;
        }
        
        log.info("Deploying event-driven approval process...");
        
        // Create process definition
        ProcessDefinition processDef = new ProcessDefinition();
        processDef.setProcessKey("eventDrivenApprovalProcess");
        processDef.setName("Event-Driven Approval Process");
        processDef.setTenantId("*");  // Deploy to all tenants
        processDef.setDescription("Approval workflow with event-driven validation");
        processDef.setCreatedBy("system");
        processDef = processDefRepository.save(processDef);
        
        List<ActivityDefinition> activities = new ArrayList<>();
        
        // 1. Start Event
        ActivityDefinition start = createActivity(processDef, "startEvent", "Start", 
            ActivityDefinition.ActivityType.START_EVENT);
        start.setNextActivityId("publishValidationRequest_id");
        activities.add(start);
        
        // 2. Service Task - Publish Validation Request
        ActivityDefinition publishValidation = createActivity(processDef, "publishValidationRequest_id", 
            "Request Validation", ActivityDefinition.ActivityType.SERVICE_TASK);
        publishValidation.setRoutingKey("validation.request.system");
        publishValidation.setNextActivityId("waitForValidationResult_id");
        activities.add(publishValidation);
        
        // 3. Receive Task - Wait for Validation
        ActivityDefinition waitValidation = createActivity(processDef, "waitForValidationResult_id",
            "Wait for Validation", ActivityDefinition.ActivityType.RECEIVE_TASK);
        waitValidation.setNextActivityId("checkValidation_id");
        activities.add(waitValidation);
        
        // 4. Gateway - Check Budget Valid
        ActivityDefinition checkValidation = createActivity(processDef, "checkValidation_id",
            "Budget Valid?", ActivityDefinition.ActivityType.EXCLUSIVE_GATEWAY);
        checkValidation.setCondition("${budgetValid == true}");
        checkValidation.setNextActivityId("checkApproval_id"); // true path
        checkValidation.setAlternativeActivityId("endRejected_id"); // false path
        activities.add(checkValidation);
        
        // 5. Gateway - Check Needs Approval
        ActivityDefinition checkApproval = createActivity(processDef, "checkApproval_id",
            "Needs Approval?", ActivityDefinition.ActivityType.EXCLUSIVE_GATEWAY);
        checkApproval.setCondition("${needsApproval == true}");
        checkApproval.setNextActivityId("approveTask_id"); // needs approval
        checkApproval.setAlternativeActivityId("endAutoApproved_id"); // auto-approved
        activities.add(checkApproval);
        
        // 6. User Task - Approve
        ActivityDefinition approveTask = createActivity(processDef, "approveTask_id",
            "Approve Request", ActivityDefinition.ActivityType.USER_TASK);
        approveTask.setAssignee("${approverEmail}");
        approveTask.setNextActivityId("checkApprovalDecision_id");
        activities.add(approveTask);
        
        // 7. Gateway - Check Approval Decision
        ActivityDefinition checkDecision = createActivity(processDef, "checkApprovalDecision_id",
            "Approved?", ActivityDefinition.ActivityType.EXCLUSIVE_GATEWAY);
        checkDecision.setCondition("${approved == true}");
        checkDecision.setNextActivityId("endApproved_id"); // approved
        checkDecision.setAlternativeActivityId("endRejectedByApprover_id"); // rejected
        activities.add(checkDecision);
        
        // 8. End Events
        activities.add(createActivity(processDef, "endRejected_id", "Rejected", 
            ActivityDefinition.ActivityType.END_EVENT));
        activities.add(createActivity(processDef, "endAutoApproved_id", "Auto-Approved", 
            ActivityDefinition.ActivityType.END_EVENT));
        activities.add(createActivity(processDef, "endApproved_id", "Approved", 
            ActivityDefinition.ActivityType.END_EVENT));
        activities.add(createActivity(processDef, "endRejectedByApprover_id", "Rejected by Approver", 
            ActivityDefinition.ActivityType.END_EVENT));
        
        activityDefRepository.saveAll(activities);
        
        log.info("✅ Process deployed successfully: {}", processDef.getProcessKey());
    }
    
    private ActivityDefinition createActivity(ProcessDefinition processDef, String id, 
                                             String name, ActivityDefinition.ActivityType type) {
        ActivityDefinition activity = new ActivityDefinition();
        activity.setProcessDefinition(processDef);
        activity.setActivityId(id);
        activity.setActivityName(name);
        activity.setActivityType(type);
        return activity;
    }
}
