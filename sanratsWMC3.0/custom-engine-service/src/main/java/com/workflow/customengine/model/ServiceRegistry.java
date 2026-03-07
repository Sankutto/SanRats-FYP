package com.workflow.customengine.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "service_registry")
@Data
public class ServiceRegistry {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    
    @Column(nullable = false, unique = true)
    private String serviceKey;
    
    @Column(nullable = false)
    private String serviceName;
    
    @Column(nullable = false)
    private String endpoint;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Protocol protocol = Protocol.REST;
    
    private String method = "POST";
    
    @Column(columnDefinition = "TEXT")
    private String description;
    
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "service_metadata", joinColumns = @JoinColumn(name = "service_id"))
    @MapKeyColumn(name = "meta_key")
    @Column(name = "meta_value")
    private Map<String, String> metadata = new HashMap<>();
    
    private Boolean active = true;
    
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime lastHealthCheck;
    private Boolean healthy = true;
    
    public enum Protocol {
        REST,
        GRPC,
        RABBITMQ,
        KAFKA
    }
}
