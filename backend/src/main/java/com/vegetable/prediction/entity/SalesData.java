package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "sales_data")
public class SalesData {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id", nullable = false)
    private Long vegetableId;
    
    @Column(name = "sale_time", nullable = false)
    private LocalDateTime saleTime;
    
    @Column(precision = 10, scale = 2)
    private BigDecimal quantity;
    
    @Column(name = "unit_price", precision = 10, scale = 2)
    private BigDecimal unitPrice;
    
    @Column(precision = 10, scale = 2)
    private BigDecimal amount;
    
    private String unit;
    
    @Column(name = "channel_code")
    private String channelCode;
    
    @Column(name = "channel_name")
    private String channelName;
    
    @Column(name = "region_code")
    private String regionCode;
    
    @Column(name = "region_name")
    private String regionName;
    
    @Column(name = "customer_id")
    private String customerId;
    
    @Column(name = "is_promotion")
    private Boolean isPromotion = false;
    
    @Column(name = "promotion_id")
    private Long promotionId;
    
    @Column(name = "data_source")
    private String dataSource;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
