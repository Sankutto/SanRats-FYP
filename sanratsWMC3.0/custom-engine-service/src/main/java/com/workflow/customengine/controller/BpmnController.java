package com.workflow.customengine.controller;

import com.workflow.customengine.model.ProcessDefinition;
import com.workflow.customengine.service.BpmnParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/bpmn")
@RequiredArgsConstructor
public class BpmnController {
    
    private final BpmnParser bpmnParser;
    
    @PostMapping("/deploy")
    public ResponseEntity<?> deployBpmn(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "tenantId", defaultValue = "*") String tenantId,
            @RequestParam(value = "deployedBy", defaultValue = "user") String deployedBy) {
        
        try {
            log.info("📤 Deploying BPMN: {} for tenant: {}", file.getOriginalFilename(), tenantId);
            
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "File is empty"));
            }
            
            if (!file.getOriginalFilename().endsWith(".bpmn") && 
                !file.getOriginalFilename().endsWith(".bpmn20.xml") &&
                !file.getOriginalFilename().endsWith(".xml")) {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid file type. Expected .bpmn or .xml"));
            }
            
            String bpmnXml = new String(file.getBytes(), StandardCharsets.UTF_8);
            ProcessDefinition processDef = bpmnParser.parseBpmn(bpmnXml, tenantId, deployedBy);
            
            Map<String, Object> response = new HashMap<>();
            response.put("processDefinitionId", processDef.getId());
            response.put("processKey", processDef.getProcessKey());
            response.put("processName", processDef.getName());
            response.put("version", processDef.getVersion());
            response.put("tenantId", processDef.getTenantId());
            response.put("message", "BPMN deployed successfully");
            
            log.info("✅ BPMN deployed: {} ({})", processDef.getName(), processDef.getId());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("❌ BPMN deployment failed: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Deployment failed",
                "message", e.getMessage()
            ));
        }
    }
    
    @PostMapping("/deploy/xml")
    public ResponseEntity<?> deployBpmnXml(
            @RequestBody String bpmnXml,
            @RequestParam(value = "tenantId", defaultValue = "*") String tenantId,
            @RequestParam(value = "deployedBy", defaultValue = "user") String deployedBy) {
        
        try {
            log.info("📤 Deploying BPMN XML for tenant: {}", tenantId);
            
            ProcessDefinition processDef = bpmnParser.parseBpmn(bpmnXml, tenantId, deployedBy);
            
            Map<String, Object> response = new HashMap<>();
            response.put("processDefinitionId", processDef.getId());
            response.put("processKey", processDef.getProcessKey());
            response.put("processName", processDef.getName());
            response.put("version", processDef.getVersion());
            response.put("tenantId", processDef.getTenantId());
            response.put("message", "BPMN deployed successfully");
            
            log.info("✅ BPMN deployed: {} ({})", processDef.getName(), processDef.getId());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("❌ BPMN deployment failed: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Deployment failed",
                "message", e.getMessage()
            ));
        }
    }
}
