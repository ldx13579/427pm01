package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "weather_sensitivity")
public class WeatherSensitivity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id", nullable = false)
    private Long vegetableId;
    
    @Column(name = "vegetable_name")
    private String vegetableName;
    
    @Column(name = "region_code")
    private String regionCode;
    
    @Column(name = "temp_sensitivity", precision = 10, scale = 4)
    private BigDecimal tempSensitivity;
    
    @Column(name = "temp_correlation", precision = 10, scale = 4)
    private BigDecimal tempCorrelation;
    
    @Column(name = "precipitation_sensitivity", precision = 10, scale = 4)
    private BigDecimal precipitationSensitivity;
    
    @Column(name = "precipitation_correlation", precision = 10, scale = 4)
    private BigDecimal precipitationCorrelation;
    
    @Column(name = "humidity_sensitivity", precision = 10, scale = 4)
    private BigDecimal humiditySensitivity;
    
    @Column(name = "humidity_correlation", precision = 10, scale = 4)
    private BigDecimal humidityCorrelation;
    
    @Column(name = "wind_sensitivity", precision = 10, scale = 4)
    private BigDecimal windSensitivity;
    
    @Column(name = "wind_correlation", precision = 10, scale = 4)
    private BigDecimal windCorrelation;
    
    @Column(name = "optimal_temp_min", precision = 5, scale = 1)
    private BigDecimal optimalTempMin;
    
    @Column(name = "optimal_temp_max", precision = 5, scale = 1)
    private BigDecimal optimalTempMax;
    
    @Column(name = "sample_days")
    private Integer sampleDays;
    
    @Column(name = "confidence_level", precision = 5, scale = 2)
    private BigDecimal confidenceLevel;
    
    @Column(name = "last_analyzed_date")
    private LocalDate lastAnalyzedDate;
    
    @Column(name = "seasonal_factor_spring", precision = 10, scale = 4)
    private BigDecimal seasonalFactorSpring;
    
    @Column(name = "seasonal_factor_summer", precision = 10, scale = 4)
    private BigDecimal seasonalFactorSummer;
    
    @Column(name = "seasonal_factor_autumn", precision = 10, scale = 4)
    private BigDecimal seasonalFactorAutumn;
    
    @Column(name = "seasonal_factor_winter", precision = 10, scale = 4)
    private BigDecimal seasonalFactorWinter;
    
    @Column(name = "extreme_temp_impact", precision = 10, scale = 4)
    private BigDecimal extremeTempImpact;
    
    @Column(name = "heavy_rain_impact", precision = 10, scale = 4)
    private BigDecimal heavyRainImpact;
    
    @Column(name = "analysis_notes")
    private String analysisNotes;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (confidenceLevel == null) {
            confidenceLevel = BigDecimal.ZERO;
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
