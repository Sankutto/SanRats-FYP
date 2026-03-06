package com.workflow.customengine.service;

import com.workflow.customengine.model.ActivityDefinition;
import com.workflow.customengine.model.ProcessDefinition;
import com.workflow.customengine.repository.ActivityDefinitionRepository;
import com.workflow.customengine.repository.ProcessDefinitionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class BpmnParser {
    
    private final ProcessDefinitionRepository processDefRepository;
    private final ActivityDefinitionRepository activityDefRepository;
    
    @Transactional
    public ProcessDefinition parseBpmn(String bpmnXml, String tenantId, String deployedBy) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(bpmnXml.getBytes()));
            
            // Get process element
            NodeList processes = doc.getElementsByTagNameNS("http://www.omg.org/spec/BPMN/20100524/MODEL", "process");
            if (processes.getLength() == 0) {
                throw new RuntimeException("No process definition found in BPMN");
            }
            
            Element processElement = (Element) processes.item(0);
            String processId = processElement.getAttribute("id");
            String processName = processElement.getAttribute("name");
            
            log.info("📄 Parsing BPMN process: {} ({})", processName, processId);
            
            // Create process definition
            ProcessDefinition processDef = new ProcessDefinition();
            processDef.setProcessKey(processId);
            processDef.setName(processName != null && !processName.isEmpty() ? processName : processId);
            processDef.setVersion(1);
            processDef.setTenantId(tenantId);
            processDef.setDescription("Imported from BPMN XML");
            processDef.setCreatedBy(deployedBy);
            processDef = processDefRepository.save(processDef);
            
            // Parse all activities
            List<ActivityDefinition> activities = new ArrayList<>();
            Map<String, Element> elementMap = new HashMap<>();
            
            // Collect all flow elements
            collectFlowElements(processElement, elementMap);
            
            // Parse start events
            for (Element startEvent : getElementsByType(elementMap, "startEvent")) {
                ActivityDefinition activity = parseStartEvent(processDef, startEvent, elementMap);
                if (activity != null) activities.add(activity);
            }
            
            // Parse service tasks
            for (Element serviceTask : getElementsByType(elementMap, "serviceTask")) {
                ActivityDefinition activity = parseServiceTask(processDef, serviceTask, elementMap);
                if (activity != null) activities.add(activity);
            }
            
            // Parse user tasks
            for (Element userTask : getElementsByType(elementMap, "userTask")) {
                ActivityDefinition activity = parseUserTask(processDef, userTask, elementMap);
                if (activity != null) activities.add(activity);
            }
            
            // Parse exclusive gateways
            for (Element gateway : getElementsByType(elementMap, "exclusiveGateway")) {
                ActivityDefinition activity = parseExclusiveGateway(processDef, gateway, elementMap);
                if (activity != null) activities.add(activity);
            }
            
            // Parse receive tasks (message catch events)
            for (Element receiveTask : getElementsByType(elementMap, "receiveTask")) {
                ActivityDefinition activity = parseReceiveTask(processDef, receiveTask, elementMap);
                if (activity != null) activities.add(activity);
            }
            
            // Parse intermediate catch events
            for (Element catchEvent : getElementsByType(elementMap, "intermediateCatchEvent")) {
                ActivityDefinition activity = parseIntermediateCatchEvent(processDef, catchEvent, elementMap);
                if (activity != null) activities.add(activity);
            }
            
            // Parse end events
            for (Element endEvent : getElementsByType(elementMap, "endEvent")) {
                ActivityDefinition activity = parseEndEvent(processDef, endEvent);
                if (activity != null) activities.add(activity);
            }
            
            activityDefRepository.saveAll(activities);
            
            log.info("✅ BPMN parsed successfully: {} activities created", activities.size());
            return processDef;
            
        } catch (Exception e) {
            log.error("❌ Failed to parse BPMN: {}", e.getMessage(), e);
            throw new RuntimeException("BPMN parsing failed: " + e.getMessage(), e);
        }
    }
    
    private void collectFlowElements(Element parent, Map<String, Element> elementMap) {
        String[] elementTypes = {"startEvent", "endEvent", "serviceTask", "userTask", "receiveTask", 
                                 "exclusiveGateway", "sequenceFlow", "intermediateCatchEvent"};
        
        log.debug("Collecting elements from parent: {}", parent.getLocalName());
        
        for (String type : elementTypes) {
            // Try with namespace first
            NodeList elements = parent.getElementsByTagNameNS("http://www.omg.org/spec/BPMN/20100524/MODEL", type);
            
            // If no results, try without namespace (for compatibility)
            if (elements.getLength() == 0) {
                elements = parent.getElementsByTagName(type);
            }
            
            log.debug("Found {} {} elements", elements.getLength(), type);
            
            for (int i = 0; i < elements.getLength(); i++) {
                Element element = (Element) elements.item(i);
                String id = element.getAttribute("id");
                
                // For sequenceFlow, use sourceRef+targetRef as key if no id
                if (type.equals("sequenceFlow") && (id == null || id.isEmpty())) {
                    String sourceRef = element.getAttribute("sourceRef");
                    String targetRef = element.getAttribute("targetRef");
                    id = sourceRef + "_to_" + targetRef + "_" + i;
                }
                
                if (id != null && !id.isEmpty()) {
                    elementMap.put(id, element);
                    log.debug("Collected {}: {} -> {}", type, id, 
                        type.equals("sequenceFlow") ? 
                            element.getAttribute("sourceRef") + " -> " + element.getAttribute("targetRef") : 
                            element.getAttribute("name"));
                }
            }
        }
        log.info("📋 Collected {} elements from BPMN", elementMap.size());
    }
    
    private List<Element> getElementsByType(Map<String, Element> elementMap, String type) {
        List<Element> result = new ArrayList<>();
        for (Element element : elementMap.values()) {
            if (element.getLocalName().equals(type)) {
                result.add(element);
            }
        }
        return result;
    }
    
    private String findNextActivity(String sourceId, Map<String, Element> elementMap) {
        for (Element element : elementMap.values()) {
            if (element.getLocalName() != null && element.getLocalName().equals("sequenceFlow")) {
                String sourceRef = element.getAttribute("sourceRef");
                if (sourceRef != null && sourceRef.equals(sourceId)) {
                    String targetRef = element.getAttribute("targetRef");
                    log.debug("Found sequence flow: {} -> {}", sourceId, targetRef);
                    return targetRef;
                }
            }
        }
        log.debug("No next activity found for: {}", sourceId);
        return null;
    }
    
    private List<Element> findOutgoingFlows(String sourceId, Map<String, Element> elementMap) {
        List<Element> flows = new ArrayList<>();
        for (Element element : elementMap.values()) {
            if (element.getLocalName().equals("sequenceFlow")) {
                String sourceRef = element.getAttribute("sourceRef");
                if (sourceRef.equals(sourceId)) {
                    flows.add(element);
                }
            }
        }
        return flows;
    }
    
    private ActivityDefinition parseStartEvent(ProcessDefinition processDef, Element element, Map<String, Element> elementMap) {
        String id = element.getAttribute("id");
        String name = element.getAttribute("name");
        
        ActivityDefinition activity = new ActivityDefinition();
        activity.setProcessDefinition(processDef);
        activity.setActivityId(id);
        activity.setActivityName(name != null && !name.isEmpty() ? name : "Start");
        activity.setActivityType(ActivityDefinition.ActivityType.START_EVENT);
        activity.setNextActivityId(findNextActivity(id, elementMap));
        
        return activity;
    }
    
    private ActivityDefinition parseServiceTask(ProcessDefinition processDef, Element element, Map<String, Element> elementMap) {
        String id = element.getAttribute("id");
        String name = element.getAttribute("name");
        
        ActivityDefinition activity = new ActivityDefinition();
        activity.setProcessDefinition(processDef);
        activity.setActivityId(id);
        activity.setActivityName(name != null && !name.isEmpty() ? name : id);
        activity.setActivityType(ActivityDefinition.ActivityType.SERVICE_TASK);
        activity.setNextActivityId(findNextActivity(id, elementMap));
        
        // Try to extract routing key from extension elements
        NodeList extensions = element.getElementsByTagNameNS("*", "property");
        for (int i = 0; i < extensions.getLength(); i++) {
            Element prop = (Element) extensions.item(i);
            String propName = prop.getAttribute("name");
            String propValue = prop.getAttribute("value");
            if ("routingKey".equals(propName)) {
                activity.setRoutingKey(propValue);
            }
        }
        
        return activity;
    }
    
    private ActivityDefinition parseUserTask(ProcessDefinition processDef, Element element, Map<String, Element> elementMap) {
        String id = element.getAttribute("id");
        String name = element.getAttribute("name");
        String assignee = element.getAttributeNS("http://camunda.org/schema/1.0/bpmn", "assignee");
        
        ActivityDefinition activity = new ActivityDefinition();
        activity.setProcessDefinition(processDef);
        activity.setActivityId(id);
        activity.setActivityName(name != null && !name.isEmpty() ? name : id);
        activity.setActivityType(ActivityDefinition.ActivityType.USER_TASK);
        activity.setAssignee(assignee != null && !assignee.isEmpty() ? assignee : "${approverEmail}");
        activity.setNextActivityId(findNextActivity(id, elementMap));
        
        return activity;
    }
    
    private ActivityDefinition parseExclusiveGateway(ProcessDefinition processDef, Element element, Map<String, Element> elementMap) {
        String id = element.getAttribute("id");
        String name = element.getAttribute("name");
        
        List<Element> outgoingFlows = findOutgoingFlows(id, elementMap);
        
        ActivityDefinition activity = new ActivityDefinition();
        activity.setProcessDefinition(processDef);
        activity.setActivityId(id);
        activity.setActivityName(name != null && !name.isEmpty() ? name : id);
        activity.setActivityType(ActivityDefinition.ActivityType.EXCLUSIVE_GATEWAY);
        
        // Find default and conditional flows
        String defaultFlow = element.getAttribute("default");
        for (Element flow : outgoingFlows) {
            String flowId = flow.getAttribute("id");
            NodeList conditions = flow.getElementsByTagNameNS("http://www.omg.org/spec/BPMN/20100524/MODEL", "conditionExpression");
            
            if (conditions.getLength() > 0) {
                // This is the conditional flow (true path)
                String condition = conditions.item(0).getTextContent().trim();
                activity.setCondition(condition);
                activity.setNextActivityId(flow.getAttribute("targetRef"));
            } else if (flowId.equals(defaultFlow)) {
                // This is the default flow (false path)
                activity.setAlternativeActivityId(flow.getAttribute("targetRef"));
            }
        }
        
        // If no default specified, use the other flow
        if (activity.getAlternativeActivityId() == null && outgoingFlows.size() > 1) {
            for (Element flow : outgoingFlows) {
                String targetRef = flow.getAttribute("targetRef");
                if (!targetRef.equals(activity.getNextActivityId())) {
                    activity.setAlternativeActivityId(targetRef);
                    break;
                }
            }
        }
        
        return activity;
    }
    
    private ActivityDefinition parseReceiveTask(ProcessDefinition processDef, Element element, Map<String, Element> elementMap) {
        String id = element.getAttribute("id");
        String name = element.getAttribute("name");
        
        ActivityDefinition activity = new ActivityDefinition();
        activity.setProcessDefinition(processDef);
        activity.setActivityId(id);
        activity.setActivityName(name != null && !name.isEmpty() ? name : id);
        activity.setActivityType(ActivityDefinition.ActivityType.RECEIVE_TASK);
        activity.setNextActivityId(findNextActivity(id, elementMap));
        
        return activity;
    }
    
    private ActivityDefinition parseIntermediateCatchEvent(ProcessDefinition processDef, Element element, Map<String, Element> elementMap) {
        String id = element.getAttribute("id");
        String name = element.getAttribute("name");
        
        ActivityDefinition activity = new ActivityDefinition();
        activity.setProcessDefinition(processDef);
        activity.setActivityId(id);
        activity.setActivityName(name != null && !name.isEmpty() ? name : id);
        activity.setActivityType(ActivityDefinition.ActivityType.RECEIVE_TASK);
        activity.setNextActivityId(findNextActivity(id, elementMap));
        
        return activity;
    }
    
    private ActivityDefinition parseEndEvent(ProcessDefinition processDef, Element element) {
        String id = element.getAttribute("id");
        String name = element.getAttribute("name");
        
        ActivityDefinition activity = new ActivityDefinition();
        activity.setProcessDefinition(processDef);
        activity.setActivityId(id);
        activity.setActivityName(name != null && !name.isEmpty() ? name : "End");
        activity.setActivityType(ActivityDefinition.ActivityType.END_EVENT);
        
        return activity;
    }
}
