package com.vegetable.prediction.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class AdvancedAnalysisDTO {
    
    @Data
    public static class PriceArbitrageAlertDTO {
        private Long id;
        private Long vegetableId;
        private String vegetableName;
        private String originRegion;
        private String destRegion;
        private String originMarket;
        private String destMarket;
        private BigDecimal originPrice;
        private BigDecimal destPrice;
        private BigDecimal priceSpread;
        private BigDecimal spreadPercent;
        private BigDecimal thresholdPercent;
        private LocalDate alertDate;
        private String alertLevel;
        private Boolean isResolved;
        private String recommendedAction;
        private String notes;
    }
    
    @Data
    public static class PriceArbitrageSummary {
        private Long vegetableId;
        private String vegetableName;
        private BigDecimal avgOriginPrice;
        private BigDecimal avgDestPrice;
        private BigDecimal avgSpreadPercent;
        private Integer alertCount;
        private String highestAlertLevel;
        private List<String> recommendedActions;
    }
    
    @Data
    public static class InventoryLotDTO {
        private Long id;
        private Long vegetableId;
        private String vegetableName;
        private String lotNumber;
        private BigDecimal initialQuantity;
        private BigDecimal currentQuantity;
        private String unit;
        private BigDecimal purchasePrice;
        private String supplier;
        private String originRegion;
        private LocalDate receivedDate;
        private LocalDateTime receivedDateTime;
        private LocalDate expiryDate;
        private LocalDateTime expiryDateTime;
        private Integer freshnessDays;
        private Integer freshnessHours;
        private Integer remainingDays;
        private Long remainingHours;
        private BigDecimal freshnessPercent;
        private String storageLocation;
        private String lotStatus;
        private BigDecimal priorityScore;
        private Boolean isExpired;
        private Boolean isDepleted;
        private BigDecimal lossQuantity;
        private Boolean isMustClearTonight;
        private String mustClearTag;
        private Boolean broadcastTriggered;
        private LocalDateTime broadcastTriggeredAt;
        private String urgency;
    }
    
    @Data
    public static class FirstOutListDTO {
        private Long vegetableId;
        private String vegetableName;
        private String category;
        private Integer totalRemainingDays;
        private Long totalRemainingHours;
        private BigDecimal totalCurrentQuantity;
        private Integer freshnessDays;
        private Integer freshnessHours;
        private BigDecimal priorityScore;
        private BigDecimal predictedDailySales;
        private BigDecimal predicted7DaysSales;
        private Boolean needsUrgentSale;
        private Boolean isMustClearTonight;
        private String mustClearTag;
        private String urgency;
        private List<InventoryLotDTO> lots;
        private String recommendedAction;
        private String broadcastScriptContent;
    }
    
    @Data
    public static class FirstOutSummary {
        private LocalDate analysisDate;
        private Integer totalLots;
        private Integer expiringLots;
        private BigDecimal expiringQuantity;
        private BigDecimal estimatedLoss;
        private List<FirstOutListDTO> urgentItems;
        private List<FirstOutListDTO> normalItems;
    }
    
    @Data
    public static class WeatherSensitivityDTO {
        private Long id;
        private Long vegetableId;
        private String vegetableName;
        private String regionCode;
        private BigDecimal tempSensitivity;
        private BigDecimal tempCorrelation;
        private BigDecimal precipitationSensitivity;
        private BigDecimal precipitationCorrelation;
        private BigDecimal humiditySensitivity;
        private BigDecimal humidityCorrelation;
        private BigDecimal windSensitivity;
        private BigDecimal windCorrelation;
        private BigDecimal optimalTempMin;
        private BigDecimal optimalTempMax;
        private Integer sampleDays;
        private BigDecimal confidenceLevel;
        private LocalDate lastAnalyzedDate;
        private BigDecimal seasonalFactorSpring;
        private BigDecimal seasonalFactorSummer;
        private BigDecimal seasonalFactorAutumn;
        private BigDecimal seasonalFactorWinter;
        private BigDecimal extremeTempImpact;
        private BigDecimal heavyRainImpact;
        private BigDecimal highTempDeviationCoeff;
        private BigDecimal lowTempDeviationCoeff;
        private BigDecimal highTempImpact;
        private BigDecimal lowTempImpact;
        private Integer highTempCount;
        private Integer lowTempCount;
        private String tempImpactDirection;
        private BigDecimal springBaseDailySales;
        private BigDecimal summerBaseDailySales;
        private BigDecimal autumnBaseDailySales;
        private BigDecimal winterBaseDailySales;
        private BigDecimal overallBaseDailySales;
        private Integer springSalesDays;
        private Integer summerSalesDays;
        private Integer autumnSalesDays;
        private Integer winterSalesDays;
        private Integer totalSalesDays;
    }
    
    @Data
    public static class WeatherFactorImpact {
        private String factorName;
        private String factorType;
        private BigDecimal sensitivity;
        private BigDecimal correlation;
        private String impactLevel;
        private String description;
    }
    
    @Data
    public static class ExtremeWeatherAdjustment {
        private Long vegetableId;
        private String vegetableName;
        private String weatherEvent;
        private LocalDate eventDate;
        private BigDecimal recommendedStockAdjustment;
        private BigDecimal expectedSalesChange;
        private String recommendedAction;
        private BigDecimal confidenceLevel;
    }
    
    @Data
    public static class WeatherAnalysisSummary {
        private LocalDate analysisDate;
        private String regionCode;
        private Integer analyzedVegetables;
        private BigDecimal avgConfidenceLevel;
        private List<WeatherFactorImpact> topImpactingFactors;
        private List<ExtremeWeatherAdjustment> upcomingAdjustments;
    }
    
    @Data
    public static class PriceArbitrageCheckRequest {
        private Long vegetableId;
        private List<String> originMarkets;
        private List<String> destMarkets;
        private BigDecimal thresholdPercent;
    }
    
    @Data
    public static class InventoryLotCreateRequest {
        private Long vegetableId;
        private String lotNumber;
        private BigDecimal quantity;
        private String unit;
        private BigDecimal purchasePrice;
        private String supplier;
        private String originRegion;
        private LocalDate receivedDate;
        private LocalDateTime receivedDateTime;
        private Integer freshnessDays;
        private Integer freshnessHours;
        private String storageLocation;
    }
    
    @Data
    public static class WeatherSensitivityAnalyzeRequest {
        private Long vegetableId;
        private String regionCode;
        private Integer historicalDays;
    }
}
