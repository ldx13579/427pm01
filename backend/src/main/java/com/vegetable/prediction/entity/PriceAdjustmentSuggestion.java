package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "price_adjustment_suggestions")
public class PriceAdjustmentSuggestion {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id", nullable = false)
    private Long vegetableId;
    
    @Column(name = "vegetable_name")
    private String vegetableName;
    
    @Column(name = "origin_market")
    private String originMarket;
    
    @Column(name = "dest_market")
    private String destMarket;
    
    @Column(name = "origin_price", precision = 10, scale = 2)
    private BigDecimal originPrice;
    
    @Column(name = "dest_price", precision = 10, scale = 2)
    private BigDecimal destPrice;
    
    @Column(name = "price_spread", precision = 10, scale = 2)
    private BigDecimal priceSpread;
    
    @Column(name = "spread_percent", precision = 5, scale = 2)
    private BigDecimal spreadPercent;
    
    @Column(name = "suggested_discount_percent", precision = 5, scale = 2)
    private BigDecimal suggestedDiscountPercent;
    
    @Column(name = "suggested_promotion_type")
    private String suggestedPromotionType;
    
    @Column(name = "estimated_stop_loss_days")
    private Integer estimatedStopLossDays;
    
    @Column(name = "estimated_loss_amount", precision = 10, scale = 2)
    private BigDecimal estimatedLossAmount;
    
    @Column(name = "current_stock_quantity", precision = 10, scale = 2)
    private BigDecimal currentStockQuantity;
    
    @Column(name = "suggested_sales_target", precision = 10, scale = 2)
    private BigDecimal suggestedSalesTarget;
    
    @Column(name = "suggestion_date")
    private LocalDate suggestionDate;
    
    @Column(name = "status")
    private String status;
    
    @Column(name = "action_notes", columnDefinition = "TEXT")
    private String actionNotes;
    
    @Column(name = "is_implemented")
    private Boolean isImplemented = false;
    
    @Column(name = "implemented_at")
    private LocalDateTime implementedAt;
    
    @Column(name = "implemented_by")
    private String implementedBy;
    
    @Column(name = "result_notes")
    private String resultNotes;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (suggestionDate == null) {
            suggestionDate = LocalDate.now();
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
