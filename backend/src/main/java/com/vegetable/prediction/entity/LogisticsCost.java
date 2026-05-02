package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "logistics_cost")
public class LogisticsCost {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "origin_region", nullable = false)
    private String originRegion;
    
    @Column(name = "dest_region", nullable = false)
    private String destRegion;
    
    @Column(name = "cost_date", nullable = false)
    private LocalDate costDate;
    
    @Column(name = "transport_type")
    private String transportType;
    
    @Column(name = "cost_per_kg", precision = 10, scale = 2)
    private BigDecimal costPerKg;
    
    @Column(name = "cost_per_cubic", precision = 10, scale = 2)
    private BigDecimal costPerCubic;
    
    @Column(name = "estimated_time_hours")
    private Integer estimatedTimeHours;
    
    @Column(name = "fuel_surcharge", precision = 10, scale = 2)
    private BigDecimal fuelSurcharge;
    
    @Column(name = "cold_chain_cost", precision = 10, scale = 2)
    private BigDecimal coldChainCost;
    
    @Column(name = "data_source")
    private String dataSource;
    
    @Column(name = "is_cleaned")
    private Boolean isCleaned = false;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
