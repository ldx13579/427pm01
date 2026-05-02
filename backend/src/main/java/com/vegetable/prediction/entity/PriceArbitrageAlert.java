package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "price_arbitrage_alerts")
public class PriceArbitrageAlert {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id", nullable = false)
    private Long vegetableId;
    
    @Column(name = "vegetable_name")
    private String vegetableName;
    
    @Column(name = "origin_region")
    private String originRegion;
    
    @Column(name = "dest_region")
    private String destRegion;
    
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
    
    @Column(name = "threshold_percent", precision = 5, scale = 2)
    private BigDecimal thresholdPercent;
    
    @Column(name = "alert_date")
    private LocalDate alertDate;
    
    @Column(name = "alert_level")
    private String alertLevel;
    
    @Column(name = "is_resolved")
    private Boolean isResolved = false;
    
    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;
    
    @Column(name = "recommended_action")
    private String recommendedAction;
    
    @Column(name = "notes")
    private String notes;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (alertDate == null) {
            alertDate = LocalDate.now();
        }
    }
}
