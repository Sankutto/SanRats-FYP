package com.workflow.customengine.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessInstanceDetailsResponse {
    private String processInstanceId;
    private String processDefinitionKey;
    private String processDefinitionName;
    private String businessKey;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long durationInMillis;
    private String status; // RUNNING, WAITING, COMPLETED, FAILED
    private String tenantId;
    private String currentActivityId;
    private List<ActivityInstanceInfo> activities;
    private Map<String, Object> variables;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActivityInstanceInfo {
        private String activityId;
        private String activityName;
        private String activityType;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Long durationInMillis;
        private String status; // COMPLETED, ACTIVE, FAILED
        private Integer injectionCount; // Number of injections executed at this activity
    }
}
