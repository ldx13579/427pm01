package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "market_prices", 
       uniqueConstraints = @UniqueConstraint(columnNames = {"vegetableId", "market", "priceDate"}))
public class MarketPrice {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id", nullable = false)
    private Long vegetableId;
    
    @Column(nullable = false)
    private String market;
    
    @Column(name = "price_date", nullable = false)
    private LocalDate priceDate;
    
    @Column(name = "opening_price", precision = 10, scale = 2)
    private BigDecimal openingPrice;
    
    @Column(name = "closing_price", precision = 10, scale = 2)
    private BigDecimal closingPrice;
    
    @Column(name = "highest_price", precision = 10, scale = 2)
    private BigDecimal highestPrice;
    
    @Column(name = "lowest_price", precision = 10, scale = 2)
    private BigDecimal lowestPrice;
    
    @Column(name = "avg_price", precision = 10, scale = 2)
    private BigDecimal avgPrice;
    
    @Column(name = "volume_quantity")
    private Double volumeQuantity;
    
    private String unit;
    
    @Column(name = "data_source")
    private String dataSource;
    
    @Column(name = "is_cleaned")
    private Boolean isCleaned = false;
    
    @Column(name = "cleaning_notes")
    private String cleaningNotes;
    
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
