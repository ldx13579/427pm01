package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "promotion_history")
public class PromotionHistory {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "promotion_name", nullable = false)
    private String promotionName;
    
    @Column(name = "vegetable_id")
    private Long vegetableId;
    
    @Column(name = "channel_code")
    private String channelCode;
    
    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;
    
    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;
    
    @Column(name = "discount_type")
    private String discountType;
    
    @Column(name = "discount_value", precision = 10, scale = 2)
    private BigDecimal discountValue;
    
    @Column(name = "original_price", precision = 10, scale = 2)
    private BigDecimal originalPrice;
    
    @Column(name = "promotion_price", precision = 10, scale = 2)
    private BigDecimal promotionPrice;
    
    @Column(name = "target_sales_qty")
    private Integer targetSalesQty;
    
    @Column(name = "actual_sales_qty")
    private Integer actualSalesQty;
    
    @Column(name = "total_revenue", precision = 15, scale = 2)
    private BigDecimal totalRevenue;
    
    @Column(name = "roi", precision = 10, scale = 2)
    private BigDecimal roi;
    
    @Column(name = "inventory_before")
    private Integer inventoryBefore;
    
    @Column(name = "inventory_after")
    private Integer inventoryAfter;
    
    @Column(name = "inventory_turnover_rate", precision = 10, scale = 2)
    private BigDecimal inventoryTurnoverRate;
    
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
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
