package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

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
    
    @Column(name = "received_time")
    private LocalTime receivedTime;
    
    @Column(name = "received_datetime")
    private LocalDateTime receivedDateTime;
    
    @Column(name = "expiry_date")
    private LocalDate expiryDate;
    
    @Column(name = "expiry_time")
    private LocalTime expiryTime;
    
    @Column(name = "expiry_datetime")
    private LocalDateTime expiryDateTime;
    
    @Column(name = "freshness_days")
    private Integer freshnessDays;
    
    @Column(name = "freshness_hours")
    private Integer freshnessHours;
    
    @Column(name = "remaining_days")
    private Integer remainingDays;
    
    @Column(name = "remaining_hours")
    private Long remainingHours;
    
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
    
    @Column(name = "is_must_clear_tonight")
    private Boolean isMustClearTonight = false;
    
    @Column(name = "must_clear_tag")
    private String mustClearTag;
    
    @Column(name = "broadcast_triggered")
    private Boolean broadcastTriggered = false;
    
    @Column(name = "broadcast_triggered_at")
    private LocalDateTime broadcastTriggeredAt;
    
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
        if (receivedDateTime == null) {
            if (receivedTime != null) {
                receivedDateTime = LocalDateTime.of(receivedDate, receivedTime);
            } else {
                receivedDateTime = LocalDateTime.now();
            }
        }
        if (freshnessHours == null && freshnessDays != null) {
            freshnessHours = freshnessDays * 24;
        }
        if (expiryDateTime == null && freshnessHours != null) {
            expiryDateTime = receivedDateTime.plusHours(freshnessHours);
            expiryDate = expiryDateTime.toLocalDate();
            expiryTime = expiryDateTime.toLocalTime();
        } else if (expiryDate != null && expiryTime == null) {
            expiryTime = LocalTime.of(23, 59, 59);
            expiryDateTime = LocalDateTime.of(expiryDate, expiryTime);
        }
        calculateRemainingHours();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
        calculateRemainingHours();
    }
    
    public void calculateRemainingHours() {
        if (expiryDateTime != null) {
            LocalDateTime now = LocalDateTime.now();
            Duration duration = Duration.between(now, expiryDateTime);
            remainingHours = duration.toHours();
            
            if (remainingDays == null || freshnessDays != null) {
                if (remainingHours >= 0) {
                    remainingDays = (int) Math.ceil((double) remainingHours / 24);
                } else {
                    remainingDays = -1;
                }
            }
            
            if (freshnessHours != null && freshnessHours > 0) {
                long effectiveHours = Math.max(0, remainingHours);
                freshnessPercent = BigDecimal.valueOf(effectiveHours)
                    .divide(BigDecimal.valueOf(freshnessHours), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
            } else if (freshnessDays != null && freshnessDays > 0) {
                int effectiveDays = Math.max(0, remainingDays);
                freshnessPercent = BigDecimal.valueOf(effectiveDays)
                    .divide(BigDecimal.valueOf(freshnessDays), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
            }
            
            isExpired = remainingHours < 0;
            
            if (remainingHours >= 0 && remainingHours <= 6) {
                isMustClearTonight = true;
                mustClearTag = "今晚必清";
            } else {
                isMustClearTonight = false;
                mustClearTag = null;
            }
        }
        if (currentQuantity != null) {
            isDepleted = currentQuantity.compareTo(BigDecimal.ZERO) <= 0;
        }
    }
    
    public void calculateRemainingDays() {
        calculateRemainingHours();
    }
}
