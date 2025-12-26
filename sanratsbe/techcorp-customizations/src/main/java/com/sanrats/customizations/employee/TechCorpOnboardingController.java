package com.sanrats.customizations.employee;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * TechCorp Employee Onboarding Customization.
 * 
 * Extension Point: employee.onboarding.workflow (AFTER mode)
 * 
 * TechCorp-specific onboarding actions:
 * - Create GitHub organization account
 * - Create Slack workspace account
 * - Create JIRA account
 * - Assign to team channels
 * - Send welcome email via SendGrid
 * - Schedule orientation meeting
 */
@RestController
@RequestMapping("/api/customizations/employee/onboarding")
@Slf4j
public class TechCorpOnboardingController {

    /**
     * Process onboarding with TechCorp-specific actions.
     * Called by TABEPM SDK after default onboarding completes.
     */
    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> onboardEmployee(@RequestBody Map<String, Object> request) {
        log.info("TechCorp onboarding customization invoked");

        // Extract the default onboarding result (passed as method result in AFTER mode)
        Map<String, Object> defaultResult = extractDefaultResult(request);
        Map<String, Object> employee = extractEmployee(request);

        Long employeeId = getLong(defaultResult, "employeeId");
        String employeeCode = (String) defaultResult.get("employeeCode");
        String fullName = (String) employee.get("fullName");
        String email = (String) employee.get("email");
        String department = (String) employee.get("department");

        @SuppressWarnings("unchecked")
        Map<String, Object> employeeMetadata = (Map<String, Object>) employee.get("metadata");
        String githubUsername = employeeMetadata != null ? (String) employeeMetadata.get("githubUsername") : null;

        // Build enhanced result
        Map<String, Object> result = new HashMap<>(defaultResult);
        List<Map<String, Object>> actions = new ArrayList<>();

        // Copy existing actions
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> existingActions = (List<Map<String, Object>>) defaultResult.get("actions");
        if (existingActions != null) {
            actions.addAll(existingActions);
        }

        // TechCorp Action 1: Create GitHub Organization Account
        if (githubUsername != null) {
            boolean githubSuccess = simulateGitHubAccountCreation(githubUsername, department);
            actions.add(createAction(
                    "GITHUB_ORG_ACCOUNT",
                    githubSuccess ? "COMPLETED" : "FAILED",
                    githubSuccess
                            ? "Added " + githubUsername + " to TechCorp GitHub organization with " + department
                                    + " team access"
                            : "Failed to add to GitHub organization - manual setup required"));
        }

        // TechCorp Action 2: Create Slack Account
        String slackHandle = createSlackHandle(fullName, email);
        boolean slackSuccess = simulateSlackAccountCreation(slackHandle, department);
        actions.add(createAction(
                "SLACK_ACCOUNT",
                slackSuccess ? "COMPLETED" : "FAILED",
                slackSuccess
                        ? "Created Slack account @" + slackHandle + " and added to #"
                                + department.toLowerCase().replace(" ", "-") + " channel"
                        : "Failed to create Slack account - manual setup required"));

        // TechCorp Action 3: Create JIRA Account
        boolean jiraSuccess = simulateJiraAccountCreation(email, department);
        actions.add(createAction(
                "JIRA_ACCOUNT",
                jiraSuccess ? "COMPLETED" : "FAILED",
                jiraSuccess
                        ? "Created JIRA account with " + department + " project access"
                        : "Failed to create JIRA account - manual setup required"));

        // TechCorp Action 4: Send Welcome Email
        boolean emailSuccess = simulateSendGridWelcomeEmail(email, fullName, employeeCode);
        actions.add(createAction(
                "WELCOME_EMAIL",
                emailSuccess ? "COMPLETED" : "PENDING",
                emailSuccess
                        ? "Welcome email sent via SendGrid to " + email
                        : "Welcome email queued for delivery"));

        // TechCorp Action 5: Schedule Orientation
        LocalDate orientationDate = LocalDate.now().plusDays(2);
        // Skip weekends
        while (orientationDate.getDayOfWeek().getValue() > 5) {
            orientationDate = orientationDate.plusDays(1);
        }
        actions.add(createAction(
                "ORIENTATION_SCHEDULED",
                "COMPLETED",
                "Tech orientation scheduled for " + orientationDate + " at 10:00 AM via Google Meet"));

        // TechCorp Action 6: Assign Mentor (for Engineering)
        if ("Engineering".equals(department)) {
            String mentor = assignMentor(department);
            actions.add(createAction(
                    "MENTOR_ASSIGNED",
                    "COMPLETED",
                    "Assigned mentor: " + mentor + " - Slack DM introduction sent"));
        }

        // TechCorp Action 7: MacBook Pro Provisioning
        actions.add(createAction(
                "HARDWARE_PROVISIONING",
                "PENDING",
                "MacBook Pro M3 requested from IT - estimated delivery: 3-5 business days"));

        // Update result
        result.put("actions", actions);
        result.put("success", true);
        result.put("completedAt", LocalDateTime.now().toString());

        // Enhanced metadata
        @SuppressWarnings("unchecked")
        Map<String, Object> metadata = (Map<String, Object>) result.getOrDefault("metadata", new HashMap<>());
        metadata.put("onboardingType", "TECHCORP_ENHANCED");
        metadata.put("slackHandle", slackHandle);
        metadata.put("githubOrg", "techcorp");
        metadata.put("jiraProject", department.toUpperCase().replace(" ", "") + "-DEV");
        metadata.put("orientationDate", orientationDate.toString());
        metadata.put("customizationVersion", "1.0.0");
        result.put("metadata", metadata);

        log.info("TechCorp onboarding completed for employee {} with {} actions",
                employeeId, actions.size());

        return ResponseEntity.ok(Map.of(
                "success", true,
                "result", result));
    }

    private Map<String, Object> extractDefaultResult(Map<String, Object> request) {
        // In AFTER mode, the SDK passes the original method's return value
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) request.get("previousResult");
        return result != null ? new HashMap<>(result) : new HashMap<>();
    }

    private Map<String, Object> extractEmployee(Map<String, Object> request) {
        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        if (args != null && !args.isEmpty()) {
            @SuppressWarnings("unchecked")
            Map<String, Object> employee = (Map<String, Object>) args.get(0);
            return employee != null ? employee : new HashMap<>();
        }
        return new HashMap<>();
    }

    private Long getLong(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Long)
            return (Long) value;
        if (value instanceof Integer)
            return ((Integer) value).longValue();
        if (value instanceof String)
            return Long.parseLong((String) value);
        return null;
    }

    private Map<String, Object> createAction(String name, String status, String description) {
        Map<String, Object> action = new HashMap<>();
        action.put("name", name);
        action.put("status", status);
        action.put("description", description);
        action.put("timestamp", LocalDateTime.now().toString());
        return action;
    }

    private String createSlackHandle(String fullName, String email) {
        // Generate Slack handle from name
        String[] parts = fullName.toLowerCase().split("\\s+");
        if (parts.length >= 2) {
            return parts[0].charAt(0) + parts[parts.length - 1];
        }
        return email.split("@")[0];
    }

    private String assignMentor(String department) {
        // Simulated mentor assignment
        Map<String, String> mentors = Map.of(
                "Engineering", "Sarah Chen (Staff Engineer)",
                "Product", "Mike Rodriguez (Senior PM)",
                "Design", "Emma Watson (Lead Designer)",
                "DevOps", "James Kim (Principal SRE)",
                "QA", "Lisa Park (QA Lead)");
        return mentors.getOrDefault(department, "TBD - HR will assign");
    }

    // Simulated external service calls
    private boolean simulateGitHubAccountCreation(String username, String department) {
        log.info("Simulating GitHub org invite for {} to {} team", username, department);
        return true; // Simulate success
    }

    private boolean simulateSlackAccountCreation(String handle, String department) {
        log.info("Simulating Slack account creation for @{}", handle);
        return true;
    }

    private boolean simulateJiraAccountCreation(String email, String department) {
        log.info("Simulating JIRA account creation for {}", email);
        return true;
    }

    private boolean simulateSendGridWelcomeEmail(String email, String name, String employeeCode) {
        log.info("Simulating SendGrid welcome email to {} ({})", name, email);
        return true;
    }
}
