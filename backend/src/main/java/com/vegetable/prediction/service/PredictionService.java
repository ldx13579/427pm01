package com.vegetable.prediction.service;

import com.vegetable.prediction.dto.PredictionDTO.*;
import com.vegetable.prediction.entity.MarketPrice;
import com.vegetable.prediction.entity.PredictionResult;
import com.vegetable.prediction.entity.SalesData;
import com.vegetable.prediction.entity.Vegetable;
import com.vegetable.prediction.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PredictionService {
    
    private final PredictionResultRepository predictionResultRepository;
    private final MarketPriceRepository marketPriceRepository;
    private final SalesDataRepository salesDataRepository;
    private final VegetableRepository vegetableRepository;
    private final RestTemplate restTemplate;
    
    @Value("${app.prediction.service-url:http://localhost:5000}")
    private String predictionServiceUrl;
    
    @Value("${app.prediction.prediction-days:7}")
    private int defaultPredictionDays;
    
    @Scheduled(cron = "0 0 2 * * ?")
    public void scheduledPrediction() {
        log.info("Starting scheduled prediction...");
        vegetableRepository.findByIsActiveTrue().forEach(veg -> {
            try {
                predictSales(veg.getId(), defaultPredictionDays);
                predictPrices(veg.getId(), defaultPredictionDays);
            } catch (Exception e) {
                log.error("Prediction failed for vegetable: {}", veg.getName(), e);
            }
        });
        log.info("Scheduled prediction completed.");
    }
    
    @Transactional
    public PredictionResponse predictSales(Long vegetableId, int days) {
        return runPrediction(vegetableId, "SALES", days);
    }
    
    @Transactional
    public PredictionResponse predictPrices(Long vegetableId, int days) {
        return runPrediction(vegetableId, "PRICE", days);
    }
    
    private PredictionResponse runPrediction(Long vegetableId, String type, int days) {
        Vegetable vegetable = vegetableRepository.findById(vegetableId)
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + vegetableId));
        
        List<HistoricalDataPoint> historicalData = getHistoricalData(vegetableId, type);
        
        if (historicalData.size() < 30) {
            log.warn("Insufficient historical data for {}, using fallback prediction", vegetable.getName());
            return generateFallbackPrediction(vegetable, type, days);
        }
        
        PredictionResponse response;
        try {
            response = callPredictionService(vegetable, historicalData, type, days);
        } catch (Exception e) {
            log.warn("Prediction service unavailable, using fallback: {}", e.getMessage());
            response = generateFallbackPrediction(vegetable, type, days);
        }
        
        savePredictionResults(vegetableId, type, response);
        
        return response;
    }
    
    private List<HistoricalDataPoint> getHistoricalData(Long vegetableId, String type) {
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(365);
        
        if ("SALES".equals(type)) {
            LocalDateTime startTime = startDate.atStartOfDay();
            LocalDateTime endTime = endDate.atTime(23, 59, 59);
            
            List<SalesData> salesData = salesDataRepository
                .findByVegetableIdAndSaleTimeBetween(vegetableId, startTime, endTime);
            
            Map<LocalDate, BigDecimal> dailySales = salesData.stream()
                .collect(Collectors.groupingBy(
                    s -> s.getSaleTime().toLocalDate(),
                    Collectors.reducing(
                        BigDecimal.ZERO,
                        SalesData::getQuantity,
                        BigDecimal::add
                    )
                ));
            
            return dailySales.entrySet().stream()
                .map(entry -> {
                    HistoricalDataPoint point = new HistoricalDataPoint();
                    point.setDate(entry.getKey());
                    point.setValue(entry.getValue());
                    point.setType("SALES");
                    return point;
                })
                .sorted(Comparator.comparing(HistoricalDataPoint::getDate))
                .collect(Collectors.toList());
        } else {
            List<MarketPrice> prices = marketPriceRepository
                .findByVegetableIdAndPriceDateBetween(vegetableId, startDate, endDate);
            
            Map<LocalDate, BigDecimal> avgPrices = prices.stream()
                .filter(p -> p.getAvgPrice() != null)
                .collect(Collectors.groupingBy(
                    MarketPrice::getPriceDate,
                    Collectors.averagingDouble(p -> p.getAvgPrice().doubleValue())
                ))
                .entrySet().stream()
                .collect(Collectors.toMap(
                    Map.Entry::getKey,
                    e -> BigDecimal.valueOf(e.getValue())
                ));
            
            return avgPrices.entrySet().stream()
                .map(entry -> {
                    HistoricalDataPoint point = new HistoricalDataPoint();
                    point.setDate(entry.getKey());
                    point.setValue(entry.getValue());
                    point.setType("PRICE");
                    return point;
                })
                .sorted(Comparator.comparing(HistoricalDataPoint::getDate))
                .collect(Collectors.toList());
        }
    }
    
    private PredictionResponse callPredictionService(Vegetable vegetable, 
            List<HistoricalDataPoint> historicalData, String type, int days) {
        
        String url = predictionServiceUrl + "/predict";
        
        Map<String, Object> request = new HashMap<>();
        request.put("vegetableId", vegetable.getId());
        request.put("vegetableName", vegetable.getName());
        request.put("predictionType", type);
        request.put("predictionDays", days);
        request.put("historicalData", historicalData);
        
        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(url, request, Map.class);
            
            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                return parsePredictionResponse(vegetable, type, response.getBody());
            }
        } catch (Exception e) {
            log.error("Error calling prediction service: {}", e.getMessage());
        }
        
        return generateFallbackPrediction(vegetable, type, days);
    }
    
    private PredictionResponse parsePredictionResponse(Vegetable vegetable, String type, 
            Map<String, Object> responseBody) {
        
        PredictionResponse response = new PredictionResponse();
        response.setVegetableId(vegetable.getId());
        response.setVegetableName(vegetable.getName());
        response.setPredictionType(type);
        response.setPredictionDate(LocalDate.now());
        response.setModelName((String) responseBody.getOrDefault("modelName", "Prophet"));
        response.setTrendDirection((String) responseBody.getOrDefault("trendDirection", "STABLE"));
        
        List<Map<String, Object>> predictionsData = (List<Map<String, Object>>) 
            responseBody.getOrDefault("predictions", new ArrayList<>());
        
        List<PredictionItem> items = predictionsData.stream()
            .map(this::convertToPredictionItem)
            .collect(Collectors.toList());
        
        response.setPredictions(items);
        
        return response;
    }
    
    private PredictionItem convertToPredictionItem(Map<String, Object> data) {
        PredictionItem item = new PredictionItem();
        
        Object dateObj = data.get("date");
        if (dateObj instanceof String) {
            item.setDate(LocalDate.parse((String) dateObj));
        } else if (dateObj instanceof LocalDate) {
            item.setDate((LocalDate) dateObj);
        }
        
        item.setPredictedValue(convertToBigDecimal(data.get("predictedValue")));
        item.setLowerBound(convertToBigDecimal(data.get("lowerBound")));
        item.setUpperBound(convertToBigDecimal(data.get("upperBound")));
        item.setConfidenceLevel(convertToBigDecimal(data.get("confidenceLevel")));
        
        if (item.getConfidenceLevel() == null) {
            item.setConfidenceLevel(BigDecimal.valueOf(0.95));
        }
        
        return item;
    }
    
    private BigDecimal convertToBigDecimal(Object value) {
        if (value == null) return null;
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return BigDecimal.valueOf(((Number) value).doubleValue());
        try {
            return new BigDecimal(value.toString());
        } catch (Exception e) {
            return null;
        }
    }
    
    private PredictionResponse generateFallbackPrediction(Vegetable vegetable, String type, int days) {
        PredictionResponse response = new PredictionResponse();
        response.setVegetableId(vegetable.getId());
        response.setVegetableName(vegetable.getName());
        response.setPredictionType(type);
        response.setPredictionDate(LocalDate.now());
        response.setModelName("SimpleTrendModel");
        response.setTrendDirection("STABLE");
        
        List<HistoricalDataPoint> historicalData = getHistoricalData(vegetable.getId(), type);
        BigDecimal baseValue = historicalData.isEmpty() ? 
            BigDecimal.valueOf("SALES".equals(type) ? 100 : 5) :
            historicalData.stream()
                .map(HistoricalDataPoint::getValue)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(Math.max(1, historicalData.size())), 2, RoundingMode.HALF_UP);
        
        List<PredictionItem> items = new ArrayList<>();
        Random random = new Random();
        
        for (int i = 1; i <= days; i++) {
            PredictionItem item = new PredictionItem();
            item.setDate(LocalDate.now().plusDays(i));
            
            BigDecimal variation = BigDecimal.valueOf((random.nextDouble() - 0.5) * 0.15);
            BigDecimal predicted = baseValue.multiply(BigDecimal.ONE.add(variation));
            
            item.setPredictedValue(predicted.setScale(2, RoundingMode.HALF_UP));
            item.setLowerBound(predicted.multiply(BigDecimal.valueOf(0.85)).setScale(2, RoundingMode.HALF_UP));
            item.setUpperBound(predicted.multiply(BigDecimal.valueOf(1.15)).setScale(2, RoundingMode.HALF_UP));
            item.setConfidenceLevel(BigDecimal.valueOf(0.85));
            
            items.add(item);
        }
        
        response.setPredictions(items);
        
        return response;
    }
    
    private void savePredictionResults(Long vegetableId, String type, PredictionResponse response) {
        LocalDate predictionDate = response.getPredictionDate();
        
        response.getPredictions().forEach(item -> {
            PredictionResult result = new PredictionResult();
            result.setVegetableId(vegetableId);
            result.setPredictionType(type);
            result.setPredictionDate(predictionDate);
            result.setTargetDate(item.getDate());
            result.setPredictedValue(item.getPredictedValue());
            result.setLowerBound(item.getLowerBound());
            result.setUpperBound(item.getUpperBound());
            result.setConfidenceLevel(item.getConfidenceLevel());
            result.setModelName(response.getModelName());
            result.setTrendDirection(response.getTrendDirection());
            
            predictionResultRepository.save(result);
        });
    }
    
    @Cacheable(value = "predictions", key = "#vegetableId + '_' + #type + '_' + T(java.time.LocalDate).now().toString()")
    public PredictionResponse getLatestPrediction(Long vegetableId, String type) {
        Vegetable vegetable = vegetableRepository.findById(vegetableId)
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + vegetableId));
        
        List<PredictionResult> results = predictionResultRepository
            .findLatestPredictions(vegetableId, type);
        
        if (results.isEmpty()) {
            return predictSales(vegetableId, defaultPredictionDays);
        }
        
        PredictionResponse response = new PredictionResponse();
        response.setVegetableId(vegetableId);
        response.setVegetableName(vegetable.getName());
        response.setPredictionType(type);
        response.setPredictionDate(results.get(0).getPredictionDate());
        response.setModelName(results.get(0).getModelName());
        response.setTrendDirection(results.get(0).getTrendDirection());
        
        List<PredictionItem> items = results.stream()
            .sorted(Comparator.comparing(PredictionResult::getTargetDate))
            .map(result -> {
                PredictionItem item = new PredictionItem();
                item.setDate(result.getTargetDate());
                item.setPredictedValue(result.getPredictedValue());
                item.setLowerBound(result.getLowerBound());
                item.setUpperBound(result.getUpperBound());
                item.setConfidenceLevel(result.getConfidenceLevel());
                return item;
            })
            .collect(Collectors.toList());
        
        response.setPredictions(items);
        
        return response;
    }
    
    public List<PredictionComparison> getPredictionAccuracy(Long vegetableId, String type, int days) {
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(days);
        
        List<PredictionResult> predictions = predictionResultRepository
            .findByVegetableIdAndTargetDateBetween(vegetableId, startDate, endDate);
        
        return predictions.stream()
            .filter(p -> p.getActualValue() != null)
            .map(p -> {
                PredictionComparison comparison = new PredictionComparison();
                comparison.setTargetDate(p.getTargetDate());
                comparison.setPredictedValue(p.getPredictedValue());
                comparison.setActualValue(p.getActualValue());
                comparison.setErrorRate(p.getErrorRate());
                comparison.setLowerBound(p.getLowerBound());
                comparison.setUpperBound(p.getUpperBound());
                return comparison;
            })
            .collect(Collectors.toList());
    }
    
    public List<HistoricalDataPoint> getHistoricalDataForChart(Long vegetableId, String type, int days) {
        return getHistoricalData(vegetableId, type).stream()
            .sorted(Comparator.comparing(HistoricalDataPoint::getDate, Comparator.reverseOrder()))
            .limit(days)
            .sorted(Comparator.comparing(HistoricalDataPoint::getDate))
            .collect(Collectors.toList());
    }
}
