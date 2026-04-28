package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "weather_data", 
       uniqueConstraints = @UniqueConstraint(columnNames = {"regionCode", "weatherDate"}))
public class WeatherData {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "region_code", nullable = false)
    private String regionCode;
    
    @Column(name = "region_name")
    private String regionName;
    
    @Column(name = "weather_date", nullable = false)
    private LocalDate weatherDate;
    
    @Column(name = "temp_high", precision = 5, scale = 1)
    private BigDecimal tempHigh;
    
    @Column(name = "temp_low", precision = 5, scale = 1)
    private BigDecimal tempLow;
    
    @Column(name = "temp_avg", precision = 5, scale = 1)
    private BigDecimal tempAvg;
    
    @Column(name = "weather_condition")
    private String weatherCondition;
    
    @Column(precision = 5, scale = 1)
    private BigDecimal humidity;
    
    @Column(name = "wind_speed", precision = 5, scale = 1)
    private BigDecimal windSpeed;
    
    @Column(name = "wind_direction")
    private String windDirection;
    
    @Column(name = "precipitation", precision = 5, scale = 1)
    private BigDecimal precipitation;
    
    @Column(name = "data_source")
    private String dataSource;
    
    @Column(name = "is_cleaned")
    private Boolean isCleaned = false;
    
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
