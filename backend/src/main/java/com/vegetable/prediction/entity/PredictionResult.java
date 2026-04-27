package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "prediction_results")
public class PredictionResult {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id", nullable = false)
    private Long vegetableId;
    
    @Column(name = "prediction_type", nullable = false)
    private String predictionType;
    
    @Column(name = "prediction_date", nullable = false)
    private LocalDate predictionDate;
    
    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;
    
    @Column(name = "predicted_value", precision = 15, scale = 4)
    private BigDecimal predictedValue;
    
    @Column(name = "lower_bound", precision = 15, scale = 4)
    private BigDecimal lowerBound;
    
    @Column(name = "upper_bound", precision = 15, scale = 4)
    private BigDecimal upperBound;
    
    @Column(name = "confidence_level", precision = 5, scale = 2)
    private BigDecimal confidenceLevel;
    
    @Column(name = "model_name")
    private String modelName;
    
    @Column(name = "model_version")
    private String modelVersion;
    
    @Column(name = "trend_direction")
    private String trendDirection;
    
    @Column(name = "seasonality_factor", precision = 10, scale = 4)
    private BigDecimal seasonalityFactor;
    
    @Column(name = "actual_value", precision = 15, scale = 4)
    private BigDecimal actualValue;
    
    @Column(name = "error_rate", precision = 10, scale = 4)
    private BigDecimal errorRate;
    
    @Column(name = "is_verified")
    private Boolean isVerified = false;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
