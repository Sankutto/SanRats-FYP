package com.workflow.engine.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.RepositoryService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * Auto-deploys BPMN files from classpath on application startup.
 * 
 * NOTE: This is optional. Tenants can also deploy BPMN processes
 * dynamically via the REST API (/api/tenants/{tenantId}/deploy)
 * by pasting BPMN XML through the UI.
 * 
 * Auto-deployment is useful for:
 * - System-wide default processes
 * - Pre-configured workflows
 * - Development/testing
 * 
 * To disable auto-deployment, comment out the @Component annotation.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BpmnDeployer implements CommandLineRunner {

    private final RepositoryService repositoryService;

    @Override
    public void run(String... args) throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:bpmn/*.bpmn20.xml");
        
        log.info("Found {} BPMN files to deploy", resources.length);
        
        for (Resource resource : resources) {
            try {
                String filename = resource.getFilename();
                log.info("Deploying BPMN: {}", filename);
                
                repositoryService.createDeployment()
                        .addInputStream(filename, resource.getInputStream())
                        .tenantId("system")  // Deploy to system tenant
                        .deploy();
                
                log.info("Successfully deployed: {}", filename);
            } catch (Exception e) {
                log.error("Failed to deploy BPMN: {}", resource.getFilename(), e);
            }
        }
    }
}
