package com.vegetable.prediction.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class MarketingDTO {
    
    @Data
    public static class OptimizationRequest {
        private Long vegetableId;
        private String channelCode;
        private List<String> userSegments;
        private BigDecimal budget;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
    }
    
    @Data
    public static class OptimizationResponse {
        private Long vegetableId;
        private String vegetableName;
        private List<Recommendation> recommendations;
        private BigDecimal expectedTotalIncrease;
        private BigDecimal expectedAverageRoi;
        private String algorithmUsed;
    }
    
    @Data
    public static class Recommendation {
        private String recommendedAction;
        private String discountType;
        private BigDecimal recommendedDiscount;
        private LocalDateTime recommendedStartTime;
        private LocalDateTime recommendedEndTime;
        private Integer recommendedQuantity;
        private BigDecimal expectedSalesIncrease;
        private BigDecimal expectedRoi;
        private BigDecimal confidenceScore;
        private String reasoning;
        private List<String> targetSegments;
    }
    
    @Data
    public static class PromotionAnalysis {
        private Long promotionId;
        private String promotionName;
        private BigDecimal actualSalesQty;
        private BigDecimal targetSalesQty;
        private BigDecimal achievementRate;
        private BigDecimal totalRevenue;
        private BigDecimal roi;
        private BigDecimal inventoryTurnoverRate;
        private String status;
    }
    
    @Data
    public static class ChannelPerformance {
        private String channelCode;
        private String channelName;
        private BigDecimal totalSales;
        private BigDecimal totalQuantity;
        private BigDecimal avgOrderValue;
        private Integer orderCount;
        private BigDecimal conversionRate;
    }
}
