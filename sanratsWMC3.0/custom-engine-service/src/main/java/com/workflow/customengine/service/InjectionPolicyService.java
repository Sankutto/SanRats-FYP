package com.workflow.customengine.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.customengine.model.InjectionExecution;
import com.workflow.customengine.model.InjectionPolicy;
import com.workflow.customengine.model.ProcessInstance;
import com.workflow.customengine.model.ServiceRegistry;
import com.workflow.customengine.repository.InjectionExecutionRepository;
import com.workflow.customengine.repository.InjectionPolicyRepository;
import com.workflow.customengine.repository.ServiceRegistryRepository;
import com.workflow.customengine.trace.TraceContext;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
public class InjectionPolicyService {

    private final InjectionPolicyRepository policyRepository;
    private final ServiceRegistryRepository serviceRegistryRepository;
    private final InjectionExecutionRepository executionRepository;
    private final ServiceInvoker serviceInvoker;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    private final Counter injectionExecutionSuccessCounter;
    private final Counter injectionExecutionFailureCounter;
    private final Counter injectionPolicyHitCounter;
    private final Counter injectionPolicyMissCounter;

    public InjectionPolicyService(
            InjectionPolicyRepository policyRepository,
            ServiceRegistryRepository serviceRegistryRepository,
            InjectionExecutionRepository executionRepository,
            ServiceInvoker serviceInvoker,
            ObjectMapper objectMapper,
            MeterRegistry meterRegistry) {
        this.policyRepository = policyRepository;
        this.serviceRegistryRepository = serviceRegistryRepository;
        this.executionRepository = executionRepository;
        this.serviceInvoker = serviceInvoker;
        this.objectMapper = objectMapper;
        this.meterRegistry = meterRegistry;
        this.injectionExecutionSuccessCounter = meterRegistry.counter("wmc.injection.execution.count", "status", "success");
        this.injectionExecutionFailureCounter = meterRegistry.counter("wmc.injection.execution.count", "status", "failed");
        this.injectionPolicyHitCounter = meterRegistry.counter("wmc.policy.lookup.result.count", "result", "hit");
        this.injectionPolicyMissCounter = meterRegistry.counter("wmc.policy.lookup.result.count", "result", "miss");
    }

    @Cacheable(
        value = "injectionPolicyLookup",
        key = "T(String).join(':', #tenantId, #processKey, #activityId, #point.name())"
    )
    public List<InjectionPolicy> getPolicies(String tenantId, String processKey,
                                             String activityId, InjectionPolicy.InjectionPoint point) {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            List<InjectionPolicy> policies = policyRepository
                .findByTenantIdAndProcessKeyAndActivityIdAndInjectionPointAndActiveTrue(
                    tenantId, processKey, activityId, point);

            return policies.stream()
                .filter(policy -> policy.getLifecycleStatus() == null
                    || policy.getLifecycleStatus() == InjectionPolicy.LifecycleStatus.ACTIVE)
                .sorted(Comparator.comparingInt(InjectionPolicy::getPriority))
                .collect(Collectors.toList());
        } finally {
            sample.stop(Timer.builder("wmc.policy.lookup.db.latency")
                .description("DB lookup time for policy resolution")
                .tag("tenantId", tenantId)
                .tag("processKey", processKey)
                .tag("activityId", activityId)
                .tag("injectionPoint", point.name())
                .register(meterRegistry));
        }
    }

    @Transactional
    public void executeInjections(ProcessInstance instance, String activityId,
                                  InjectionPolicy.InjectionPoint point) {

        Timer.Sample lookupSample = Timer.start(meterRegistry);
        List<InjectionPolicy> policies = getPolicies(
            instance.getTenantId(),
            instance.getProcessKey(),
            activityId,
            point
        );
        lookupSample.stop(Timer.builder("wmc.policy.lookup.total.latency")
            .description("Total policy lookup time including cache")
            .tag("tenantId", instance.getTenantId())
            .tag("processKey", instance.getProcessKey())
            .tag("activityId", activityId)
            .tag("injectionPoint", point.name())
            .register(meterRegistry));

        if (policies.isEmpty()) {
            injectionPolicyMissCounter.increment();
            log.debug("No injection policies found for {}/{}/{}",
                instance.getTenantId(), activityId, point);
            return;
        }
        injectionPolicyHitCounter.increment();

        log.info("Executing {} injections for activity {} ({})",
            policies.size(), activityId, point);

        for (InjectionPolicy policy : policies) {
            if (policy.getCondition() != null) {
                boolean conditionMet = evaluateCondition(policy.getCondition(), instance);
                if (!conditionMet) {
                    log.debug("Skipping injection {} - condition not met", policy.getServiceKey());
                    continue;
                }
            }

            executeInjection(instance, policy);
        }
    }

    @Transactional
    public void executeInjection(ProcessInstance instance, InjectionPolicy policy) {
        InjectionExecution execution = new InjectionExecution();
        execution.setProcessInstanceId(instance.getId());
        execution.setPolicyId(policy.getId());
        execution.setServiceKey(policy.getServiceKey());
        execution.setTenantId(instance.getTenantId());
        execution.setStatus(InjectionExecution.ExecutionStatus.IN_PROGRESS);
        execution.getTraceContext().put("processKey", instance.getProcessKey());
        execution.getTraceContext().put("activityId", instance.getCurrentActivityId());
        execution.getTraceContext().put("traceId", resolveTraceId(instance));
        execution = executionRepository.save(execution);

        try {
            ServiceRegistry service = serviceRegistryRepository
                .findByServiceKeyAndActiveTrue(policy.getServiceKey())
                .orElseThrow(() -> new RuntimeException(
                    "Service not found in registry: " + policy.getServiceKey()));

            Map<String, Object> request = new java.util.HashMap<>();
            request.put("processInstanceId", instance.getId());
            request.put("tenantId", instance.getTenantId());
            request.put("activityId", instance.getCurrentActivityId());
            request.put("injectionPolicy", policy.getServiceKey());
            request.put("traceId", resolveTraceId(instance));

            instance.getVariables().forEach((key, value) -> {
                try {
                    Object parsedValue = objectMapper.readValue(value, Object.class);
                    request.put(key, parsedValue);
                } catch (Exception e) {
                    request.put(key, value);
                }
            });

            execution.setRequestPayload(objectMapper.writeValueAsString(request));
            executionRepository.save(execution);

            long startTime = System.currentTimeMillis();
            Map<String, Object> response = serviceInvoker.invoke(
                service,
                request,
                policy.getTimeoutMs(),
                policy.getMaxRetries()
            );
            long duration = System.currentTimeMillis() - startTime;

            execution.setStatus(InjectionExecution.ExecutionStatus.SUCCESS);
            execution.setResponsePayload(objectMapper.writeValueAsString(response));
            execution.setEndTime(Instant.now());
            execution.setDurationMs(duration);
            executionRepository.save(execution);

            injectionExecutionSuccessCounter.increment();
            Timer.builder("wmc.injection.execution.latency")
                .description("Injected service call duration")
                .tag("tenantId", instance.getTenantId())
                .tag("serviceKey", policy.getServiceKey())
                .tag("status", "success")
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);

            if (response.containsKey("variables")) {
                Map<String, Object> newVars = (Map<String, Object>) response.get("variables");
                newVars.forEach((key, value) -> {
                    try {
                        instance.getVariables().put(key, objectMapper.writeValueAsString(value));
                    } catch (Exception e) {
                        instance.getVariables().put(key, value.toString());
                    }
                });
            }

            log.info("Injection {} completed in {}ms", policy.getServiceKey(), duration);
        } catch (Exception e) {
            log.error("Injection {} failed: {}", policy.getServiceKey(), e.getMessage(), e);

            execution.setStatus(InjectionExecution.ExecutionStatus.FAILED);
            execution.setErrorMessage(e.getMessage());
            execution.setEndTime(Instant.now());
            executionRepository.save(execution);

            injectionExecutionFailureCounter.increment();
            if (execution.getStartTime() != null && execution.getEndTime() != null) {
                long duration = Duration.between(execution.getStartTime(), execution.getEndTime()).toMillis();
                Timer.builder("wmc.injection.execution.latency")
                    .description("Injected service call duration")
                    .tag("tenantId", instance.getTenantId())
                    .tag("serviceKey", policy.getServiceKey())
                    .tag("status", "failed")
                    .register(meterRegistry)
                    .record(Math.max(duration, 0), TimeUnit.MILLISECONDS);
            }

            if (policy.getFailureMode() == InjectionPolicy.FailureMode.FAIL_ACTIVITY) {
                throw new RuntimeException(
                    "Critical injection failed for service: " + policy.getServiceKey(), e);
            }
        }
    }

    private boolean evaluateCondition(String condition, ProcessInstance instance) {
        try {
            String cleaned = condition.replace("${", "").replace("}", "").trim();

            if (cleaned.contains(">") || cleaned.contains("<") || cleaned.contains("==")) {
                String[] parts = cleaned.split("[><]=?|==");
                if (parts.length == 2) {
                    String varName = parts[0].trim();
                    String expectedValue = parts[1].trim();

                    String actualValue = instance.getVariables().get(varName);
                    if (actualValue != null) {
                        Object value = objectMapper.readValue(actualValue, Object.class);

                        if (cleaned.contains(">")) {
                            return Double.parseDouble(value.toString()) > Double.parseDouble(expectedValue);
                        } else if (cleaned.contains("<")) {
                            return Double.parseDouble(value.toString()) < Double.parseDouble(expectedValue);
                        } else if (cleaned.contains("==")) {
                            return value.toString().equals(expectedValue);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error evaluating condition: {}", condition, e);
        }

        return false;
    }

    @CacheEvict(value = "injectionPolicyLookup", allEntries = true)
    public void evictPolicyLookupCache() {
        log.info("Cleared policy lookup cache");
    }

    private String resolveTraceId(ProcessInstance instance) {
        String fromContext = TraceContext.currentTraceId();
        if (fromContext != null && !fromContext.isBlank()) {
            return fromContext;
        }
        String raw = instance.getVariables().get("_traceId");
        if (raw == null || raw.isBlank()) {
            return TraceContext.ensureTraceId();
        }
        try {
            return objectMapper.readValue(raw, String.class);
        } catch (Exception ignored) {
            return raw;
        }
    }
}
