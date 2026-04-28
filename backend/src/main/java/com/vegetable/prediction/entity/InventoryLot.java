package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "inventory_lots")
public class InventoryLot {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id", nullable = false)
    private Long vegetableId;
    
    @Column(name = "vegetable_name")
    private String vegetableName;
    
    @Column(name = "lot_number", unique = true)
    private String lotNumber;
    
    @Column(name = "initial_quantity", precision = 10, scale = 2)
    private BigDecimal initialQuantity;
    
    @Column(name = "current_quantity", precision = 10, scale = 2)
    private BigDecimal currentQuantity;
    
    @Column(name = "unit")
    private String unit;
    
    @Column(name = "purchase_price", precision = 10, scale = 2)
    private BigDecimal purchasePrice;
    
    @Column(name = "supplier")
    private String supplier;
    
    @Column(name = "origin_region")
    private String originRegion;
    
    @Column(name = "received_date")
    private LocalDate receivedDate;
    
    @Column(name = "expiry_date")
    private LocalDate expiryDate;
    
    @Column(name = "freshness_days")
    private Integer freshnessDays;
    
    @Column(name = "remaining_days")
    private Integer remainingDays;
    
    @Column(name = "freshness_percent")
    private BigDecimal freshnessPercent;
    
    @Column(name = "storage_location")
    private String storageLocation;
    
    @Column(name = "lot_status")
    private String lotStatus;
    
    @Column(name = "priority_score", precision = 5, scale = 2)
    private BigDecimal priorityScore;
    
    @Column(name = "is_expired")
    private Boolean isExpired = false;
    
    @Column(name = "is_depleted")
    private Boolean isDepleted = false;
    
    @Column(name = "depleted_date")
    private LocalDate depletedDate;
    
    @Column(name = "loss_quantity", precision = 10, scale = 2)
    private BigDecimal lossQuantity = BigDecimal.ZERO;
    
    @Column(name = "notes")
    private String notes;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (receivedDate == null) {
            receivedDate = LocalDate.now();
        }
        calculateRemainingDays();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
        calculateRemainingDays();
    }
    
    public void calculateRemainingDays() {
        if (expiryDate != null) {
            remainingDays = (int) LocalDate.now().until(expiryDate).getDays();
            if (freshnessDays != null && freshnessDays > 0) {
                freshnessPercent = BigDecimal.valueOf(Math.max(0, remainingDays))
                    .divide(BigDecimal.valueOf(freshnessDays), 4, java.math.RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
            }
            isExpired = remainingDays < 0;
        }
        if (currentQuantity != null) {
            isDepleted = currentQuantity.compareTo(BigDecimal.ZERO) <= 0;
        }
    }
}
