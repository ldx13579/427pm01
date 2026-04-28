package com.vegetable.prediction.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class DashboardDTO {
    
    @Data
    public static class SalesHeatmapPoint {
        private String regionCode;
        private String regionName;
        private Double longitude;
        private Double latitude;
        private BigDecimal salesAmount;
        private BigDecimal salesQuantity;
        private Integer orderCount;
        private String value;
    }
    
    @Data
    public static class TrendChartData {
        private String vegetableName;
        private List<TrendPoint> historicalData;
        private List<TrendPoint> predictedData;
        private List<TrendPoint> lowerBound;
        private List<TrendPoint> upperBound;
    }
    
    @Data
    public static class TrendPoint {
        private LocalDateTime time;
        private BigDecimal value;
        private String type;
    }
    
    @Data
    public static class ROIDashboard {
        private BigDecimal totalRevenue;
        private BigDecimal totalCost;
        private BigDecimal totalProfit;
        private BigDecimal overallRoi;
        private List<ChannelROI> channelROIs;
        private List<PromotionROI> promotionROIs;
        private BigDecimal inventoryTurnoverRate;
        private BigDecimal customerRetentionRate;
    }
    
    @Data
    public static class ChannelROI {
        private String channelCode;
        private String channelName;
        private BigDecimal revenue;
        private BigDecimal cost;
        private BigDecimal profit;
        private BigDecimal roi;
    }
    
    @Data
    public static class PromotionROI {
        private Long promotionId;
        private String promotionName;
        private BigDecimal revenue;
        private BigDecimal cost;
        private BigDecimal profit;
        private BigDecimal roi;
        private BigDecimal inventoryReduction;
    }
    
    @Data
    public static class ProductDrillDown {
        private Long vegetableId;
        private String vegetableName;
        private String category;
        private List<ChannelPerformance> channelPerformances;
        private PredictionSummary currentPrediction;
        private InventoryStatus inventoryStatus;
    }
    
    @Data
    public static class PredictionSummary {
        private LocalDate predictionDate;
        private BigDecimal predictedSales7Days;
        private BigDecimal predictedPriceChange;
        private String trendDirection;
        private BigDecimal confidenceLevel;
    }
    
    @Data
    public static class InventoryStatus {
        private Integer currentStock;
        private Integer safetyStock;
        private Integer reorderPoint;
        private Integer daysOfInventory;
        private String inventoryStatus;
    }
    
    @Data
    public static class RealTimeStats {
        private BigDecimal todaySales;
        private BigDecimal todaySalesChange;
        private Integer todayOrders;
        private Integer todayOrdersChange;
        private BigDecimal avgOrderValue;
        private BigDecimal conversionRate;
        private List<TopProduct> topProducts;
    }
    
    @Data
    public static class TopProduct {
        private Long vegetableId;
        private String vegetableName;
        private BigDecimal salesAmount;
        private BigDecimal salesQuantity;
        private BigDecimal growthRate;
    }
}
