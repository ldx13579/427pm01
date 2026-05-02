package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "vegetables")
public class Vegetable {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, unique = true)
    private String code;
    
    @Column(nullable = false)
    private String name;
    
    private String category;
    
    private String unit;
    
    @Column(name = "freshness_days")
    private Integer freshnessDays;
    
    @Column(name = "origin_region")
    private String originRegion;
    
    @Column(name = "optimal_temp_min")
    private BigDecimal optimalTempMin;
    
    @Column(name = "optimal_temp_max")
    private BigDecimal optimalTempMax;
    
    @Column(name = "is_active")
    private Boolean isActive = true;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (freshnessDays == null) {
            freshnessDays = getDefaultFreshnessDays();
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
    
    private Integer getDefaultFreshnessDays() {
        if (category == null) return 5;
        String cat = category.toLowerCase();
        if (cat.contains("叶菜")) return 3;
        if (cat.contains("瓜类")) return 7;
        if (cat.contains("根茎")) return 14;
        if (cat.contains("茄果")) return 5;
        if (cat.contains("豆类")) return 4;
        return 5;
    }
}
