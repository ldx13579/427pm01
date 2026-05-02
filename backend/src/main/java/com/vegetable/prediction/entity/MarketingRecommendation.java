package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "marketing_recommendations")
public class MarketingRecommendation {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id", nullable = false)
    private Long vegetableId;
    
    @Column(name = "channel_code")
    private String channelCode;
    
    @Column(name = "recommendation_type")
    private String recommendationType;
    
    @Column(name = "recommended_action")
    private String recommendedAction;
    
    @Column(name = "discount_type")
    private String discountType;
    
    @Column(name = "recommended_discount", precision = 10, scale = 2)
    private BigDecimal recommendedDiscount;
    
    @Column(name = "recommended_start_time")
    private LocalDateTime recommendedStartTime;
    
    @Column(name = "recommended_end_time")
    private LocalDateTime recommendedEndTime;
    
    @Column(name = "recommended_quantity")
    private Integer recommendedQuantity;
    
    @Column(name = "expected_sales_increase", precision = 10, scale = 2)
    private BigDecimal expectedSalesIncrease;
    
    @Column(name = "expected_roi", precision = 10, scale = 2)
    private BigDecimal expectedRoi;
    
    @Column(name = "confidence_score", precision = 10, scale = 2)
    private BigDecimal confidenceScore;
    
    @Column(name = "algorithm_used")
    private String algorithmUsed;
    
    @Column(name = "reasoning")
    private String reasoning;
    
    @Column(name = "is_approved")
    private Boolean isApproved = false;
    
    @Column(name = "is_executed")
    private Boolean isExecuted = false;
    
    @Column(name = "execution_id")
    private Long executionId;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
