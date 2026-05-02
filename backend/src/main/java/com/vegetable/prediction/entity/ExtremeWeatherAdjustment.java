package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "extreme_weather_adjustments")
public class ExtremeWeatherAdjustment {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id", nullable = false)
    private Long vegetableId;
    
    @Column(name = "vegetable_name")
    private String vegetableName;
    
    @Column(name = "region_code")
    private String regionCode;
    
    @Column(name = "weather_event_type")
    private String weatherEventType;
    
    @Column(name = "weather_event_description")
    private String weatherEventDescription;
    
    @Column(name = "forecast_start_date")
    private LocalDate forecastStartDate;
    
    @Column(name = "forecast_end_date")
    private LocalDate forecastEndDate;
    
    @Column(name = "forecast_hours")
    private Integer forecastHours;
    
    @Column(name = "temp_sensitivity", precision = 10, scale = 4)
    private BigDecimal tempSensitivity;
    
    @Column(name = "precipitation_sensitivity", precision = 10, scale = 4)
    private BigDecimal precipitationSensitivity;
    
    @Column(name = "wind_sensitivity", precision = 10, scale = 4)
    private BigDecimal windSensitivity;
    
    @Column(name = "suggested_stock_adjustment_percent", precision = 5, scale = 2)
    private BigDecimal suggestedStockAdjustmentPercent;
    
    @Column(name = "suggested_purchase_increase_percent", precision = 5, scale = 2)
    private BigDecimal suggestedPurchaseIncreasePercent;
    
    @Column(name = "suggested_purchase_decrease_percent", precision = 5, scale = 2)
    private BigDecimal suggestedPurchaseDecreasePercent;
    
    @Column(name = "expected_sales_change_percent", precision = 5, scale = 2)
    private BigDecimal expectedSalesChangePercent;
    
    @Column(name = "current_stock_quantity", precision = 10, scale = 2)
    private BigDecimal currentStockQuantity;
    
    @Column(name = "suggested_additional_purchase", precision = 10, scale = 2)
    private BigDecimal suggestedAdditionalPurchase;
    
    @Column(name = "confidence_level", precision = 5, scale = 2)
    private BigDecimal confidenceLevel;
    
    @Column(name = "adjustment_reason", columnDefinition = "TEXT")
    private String adjustmentReason;
    
    @Column(name = "notification_sent")
    private Boolean notificationSent = false;
    
    @Column(name = "notification_sent_at")
    private LocalDateTime notificationSentAt;
    
    @Column(name = "notification_targets")
    private String notificationTargets;
    
    @Column(name = "is_accepted")
    private Boolean isAccepted;
    
    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;
    
    @Column(name = "accepted_by")
    private String acceptedBy;
    
    @Column(name = "result_notes")
    private String resultNotes;
    
    @Column(name = "adjustment_date")
    private LocalDate adjustmentDate;
    
    @Column(name = "status")
    private String status;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (adjustmentDate == null) {
            adjustmentDate = LocalDate.now();
        }
        if (status == null) {
            status = "PENDING";
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
