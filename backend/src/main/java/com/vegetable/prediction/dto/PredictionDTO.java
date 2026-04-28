package com.vegetable.prediction.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class PredictionDTO {
    
    @Data
    public static class PredictionRequest {
        private Long vegetableId;
        private String predictionType;
        private Integer predictionDays = 7;
        private LocalDate startDate;
    }
    
    @Data
    public static class PredictionResponse {
        private Long vegetableId;
        private String vegetableName;
        private String predictionType;
        private LocalDate predictionDate;
        private List<PredictionItem> predictions;
        private String modelName;
        private String trendDirection;
    }
    
    @Data
    public static class PredictionItem {
        private LocalDate date;
        private BigDecimal predictedValue;
        private BigDecimal lowerBound;
        private BigDecimal upperBound;
        private BigDecimal confidenceLevel;
    }
    
    @Data
    public static class HistoricalDataPoint {
        private LocalDate date;
        private BigDecimal value;
        private String type;
    }
    
    @Data
    public static class PredictionComparison {
        private LocalDate targetDate;
        private BigDecimal predictedValue;
        private BigDecimal actualValue;
        private BigDecimal errorRate;
        private BigDecimal lowerBound;
        private BigDecimal upperBound;
    }
}
