package com.vegetable.prediction.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppConfigProperties {
    
    private Prediction prediction = new Prediction();
    private DataCollection dataCollection = new DataCollection();
    private Marketing marketing = new Marketing();
    private Cache cache = new Cache();
    private Arbitrage arbitrage = new Arbitrage();
    private Sensitivity sensitivity = new Sensitivity();
    
    @Data
    public static class Prediction {
        private String serviceUrl = "http://localhost:5000";
        private Integer predictionDays = 7;
    }
    
    @Data
    public static class DataCollection {
        private Boolean enabled = true;
        private String schedule = "0 0 6 * * ?";
    }
    
    @Data
    public static class Marketing {
        private Boolean enableOptimization = true;
    }
    
    @Data
    public static class Cache {
        private Integer defaultExpire = 300;
    }
    
    @Data
    public static class Arbitrage {
        private Boolean enabled = true;
        private Integer defaultThresholdPercent = 10;
        private List<String> originMarkets = new ArrayList<>();
        private List<String> destMarkets = new ArrayList<>();
        private Map<String, String> marketRegionMap = new HashMap<>();
    }
    
    @Data
    public static class Sensitivity {
        private Integer historicalDays = 90;
        private Double minConfidence = 0.6;
    }
}
