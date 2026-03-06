package com.workflow.customengine.controller;

import com.workflow.customengine.model.ServiceRegistry;
import com.workflow.customengine.repository.ServiceRegistryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/services")
@RequiredArgsConstructor
public class ServiceRegistryController {
    
    private final ServiceRegistryRepository serviceRepository;
    
    @GetMapping
    public List<ServiceRegistry> getAllServices(@RequestParam(required = false) Boolean active) {
        if (active != null && active) {
            return serviceRepository.findAll().stream()
                .filter(ServiceRegistry::getActive)
                .toList();
        }
        return serviceRepository.findAll();
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ServiceRegistry> getService(@PathVariable String id) {
        return serviceRepository.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
    
    @GetMapping("/key/{serviceKey}")
    public ResponseEntity<ServiceRegistry> getServiceByKey(@PathVariable String serviceKey) {
        return serviceRepository.findByServiceKeyAndActiveTrue(serviceKey)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
    
    @PostMapping
    public ServiceRegistry createService(@RequestBody ServiceRegistry service) {
        return serviceRepository.save(service);
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<ServiceRegistry> updateService(
            @PathVariable String id,
            @RequestBody ServiceRegistry service) {
        
        return serviceRepository.findById(id)
            .map(existing -> {
                service.setId(id);
                return ResponseEntity.ok(serviceRepository.save(service));
            })
            .orElse(ResponseEntity.notFound().build());
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteService(@PathVariable String id) {
        return serviceRepository.findById(id)
            .map(service -> {
                serviceRepository.delete(service);
                return ResponseEntity.ok().<Void>build();
            })
            .orElse(ResponseEntity.notFound().build());
    }
}
