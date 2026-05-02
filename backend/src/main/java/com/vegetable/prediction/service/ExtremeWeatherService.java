package com.vegetable.prediction.service;

import com.vegetable.prediction.entity.*;
import com.vegetable.prediction.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExtremeWeatherService {
    
    private final ExtremeWeatherAdjustmentRepository adjustmentRepository;
    private final WeatherSensitivityRepository sensitivityRepository;
    private final WeatherDataRepository weatherDataRepository;
    private final SalesDataRepository salesDataRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final VegetableRepository vegetableRepository;
    
    private static final int HISTORICAL_YEARS = 2;
    private static final int FORECAST_HOURS = 72;
    private static final int FORECAST_DAYS = 3;
    
    private static final BigDecimal EXTREME_TEMP_DEVIATION = BigDecimal.valueOf(15);
    private static final BigDecimal HEAVY_PRECIPITATION = BigDecimal.valueOf(50);
    private static final BigDecimal STRONG_WIND_SPEED = BigDecimal.valueOf(20);
    
    private static final int HIGH_SENSITIVITY_THRESHOLD = 3;
    private static final int MEDIUM_SENSITIVITY_THRESHOLD = 2;
    
    @Scheduled(cron = "0 0 8 * * ?")
    @Transactional
    public void scheduledExtremeWeatherCheck() {
        log.info("Starting scheduled extreme weather check...");
        
        List<String> regionCodes = weatherDataRepository.findAllRegionCodes();
        if (regionCodes == null || regionCodes.isEmpty()) {
            regionCodes = Arrays.asList("default");
        }
        
        for (String regionCode : regionCodes) {
            try {
                checkExtremeWeatherForRegion(regionCode);
            } catch (Exception e) {
                log.error("Extreme weather check failed for region: {}", regionCode, e);
            }
        }
        
        log.info("Scheduled extreme weather check completed.");
    }
    
    private void checkExtremeWeatherForRegion(String regionCode) {
        List<WeatherData> forecastData = getWeatherForecast(regionCode);
        
        if (forecastData.isEmpty()) {
            log.debug("No weather forecast data for region: {}", regionCode);
            return;
        }
        
        boolean hasExtremeWeather = false;
        String weatherEventType = null;
        String weatherEventDescription = null;
        
        for (WeatherData weather : forecastData) {
            ExtremeWeatherAnalysis analysis = analyzeExtremeWeather(weather);
            
            if (analysis.isExtreme) {
                hasExtremeWeather = true;
                weatherEventType = analysis.eventType;
                weatherEventDescription = analysis.description;
                break;
            }
        }
        
        if (!hasExtremeWeather) {
            log.debug("No extreme weather forecast for region: {}", regionCode);
            return;
        }
        
        log.info("Detected extreme weather ({}) in region: {}", weatherEventType, regionCode);
        
        List<WeatherSensitivity> sensitivities = sensitivityRepository.findByRegionCode(regionCode);
        
        if (sensitivities.isEmpty()) {
            List<Long> vegetableIds = findVegetablesWithSalesData(regionCode);
            
            for (Long vegetableId : vegetableIds) {
                try {
                    WeatherSensitivity sensitivity = calculateTwoYearSensitivity(vegetableId, regionCode);
                    if (sensitivity != null) {
                        sensitivityRepository.save(sensitivity);
                        sensitivities.add(sensitivity);
                    }
                } catch (Exception e) {
                    log.error("Failed to calculate two-year sensitivity for vegetable: {}", vegetableId, e);
                }
            }
        }
        
        for (WeatherSensitivity sensitivity : sensitivities) {
            try {
                generateStockAdjustment(sensitivity, weatherEventType, weatherEventDescription, forecastData);
            } catch (Exception e) {
                log.error("Failed to generate stock adjustment for vegetable: {}", sensitivity.getVegetableId(), e);
            }
        }
    }
    
    private List<WeatherData> getWeatherForecast(String regionCode) {
        LocalDate today = LocalDate.now();
        LocalDate forecastEnd = today.plusDays(FORECAST_DAYS);
        
        List<WeatherData> weatherList = weatherDataRepository
            .findByRegionCodeAndWeatherDateBetween(regionCode, today, forecastEnd);
        
        if (weatherList.isEmpty()) {
            LocalDate todayMinus1 = today.minusDays(1);
            weatherList = weatherDataRepository
                .findByRegionCodeAndWeatherDateBetween(regionCode, todayMinus1, today);
        }
        
        return weatherList;
    }
    
    private ExtremeWeatherAnalysis analyzeExtremeWeather(WeatherData weather) {
        ExtremeWeatherAnalysis analysis = new ExtremeWeatherAnalysis();
        
        if (weather.getTempAvg() == null) {
            return analysis;
        }
        
        double temp = weather.getTempAvg().doubleValue();
        
        boolean isExtremeHeat = temp > 35;
        boolean isExtremeCold = temp < 5;
        
        if (isExtremeHeat) {
            analysis.isExtreme = true;
            analysis.eventType = "EXTREME_HEAT";
            analysis.description = String.format("极端高温天气，平均气温%.1f℃，超过35℃阈值", temp);
            analysis.tempDeviation = BigDecimal.valueOf(temp - 25);
        } else if (isExtremeCold) {
            analysis.isExtreme = true;
            analysis.eventType = "EXTREME_COLD";
            analysis.description = String.format("极端低温天气，平均气温%.1f℃，低于5℃阈值", temp);
            analysis.tempDeviation = BigDecimal.valueOf(15 - temp);
        }
        
        if (weather.getPrecipitation() != null) {
            double precipitation = weather.getPrecipitation().doubleValue();
            if (precipitation > 50) {
                analysis.isExtreme = true;
                if (precipitation > 100) {
                    analysis.eventType = "HEAVY_RAINSTORM";
                    analysis.description = String.format("大暴雨天气，降雨量%.1fmm，超过100mm", precipitation);
                } else {
                    analysis.eventType = "HEAVY_RAIN";
                    analysis.description = String.format("暴雨天气，降雨量%.1fmm，超过50mm阈值", precipitation);
                }
                analysis.precipitationLevel = BigDecimal.valueOf(precipitation);
            } else if (precipitation > 25) {
                analysis.eventType = "MODERATE_RAIN";
                analysis.description = String.format("中到大雨天气，降雨量%.1fmm", precipitation);
                analysis.precipitationLevel = BigDecimal.valueOf(precipitation);
            }
        }
        
        if (weather.getWindSpeed() != null) {
            double windSpeed = weather.getWindSpeed().doubleValue();
            if (windSpeed > 20) {
                analysis.isExtreme = true;
                analysis.eventType = "STRONG_WIND";
                analysis.description = String.format("强风天气，风速%.1fm/s，超过20m/s阈值", windSpeed);
                analysis.windSpeed = BigDecimal.valueOf(windSpeed);
            }
        }
        
        return analysis;
    }
    
    private List<Long> findVegetablesWithSalesData(String regionCode) {
        LocalDate twoYearsAgo = LocalDate.now().minusYears(HISTORICAL_YEARS);
        LocalDate today = LocalDate.now();
        
        List<SalesData> salesData = salesDataRepository
            .findBySaleTimeBetween(twoYearsAgo.atStartOfDay(), today.atTime(23, 59, 59));
        
        return salesData.stream()
            .map(SalesData::getVegetableId)
            .distinct()
            .collect(Collectors.toList());
    }
    
    @Transactional
    public WeatherSensitivity calculateTwoYearSensitivity(Long vegetableId, String regionCode) {
        Optional<Vegetable> vegetableOpt = vegetableRepository.findById(vegetableId);
        if (vegetableOpt.isEmpty()) {
            log.warn("Vegetable not found: {}", vegetableId);
            return null;
        }
        
        Vegetable vegetable = vegetableOpt.get();
        
        LocalDate today = LocalDate.now();
        LocalDate twoYearsAgo = today.minusYears(HISTORICAL_YEARS);
        
        List<WeatherData> weatherData = weatherDataRepository
            .findByRegionCodeAndWeatherDateBetween(regionCode, twoYearsAgo, today);
        
        List<SalesData> salesData = salesDataRepository
            .findBySaleTimeBetween(twoYearsAgo.atStartOfDay(), today.atTime(23, 59, 59)).stream()
            .filter(s -> s.getVegetableId().equals(vegetableId))
            .collect(Collectors.toList());
        
        if (weatherData.isEmpty() || salesData.isEmpty()) {
            log.warn("Insufficient data for two-year sensitivity analysis: vegetableId={}", vegetableId);
            return null;
        }
        
        Map<LocalDate, WeatherData> weatherByDate = weatherData.stream()
            .collect(Collectors.toMap(
                WeatherData::getWeatherDate,
                w -> w,
                (existing, replacement) -> existing
            ));
        
        Map<LocalDate, BigDecimal> salesByDate = salesData.stream()
            .collect(Collectors.groupingBy(
                s -> s.getSaleTime().toLocalDate(),
                Collectors.reducing(
                    BigDecimal.ZERO,
                    SalesData::getQuantity,
                    BigDecimal::add
                )
            ));
        
        List<Double> temps = new ArrayList<>();
        List<Double> sales = new ArrayList<>();
        List<Double> precipitations = new ArrayList<>();
        List<Double> windSpeeds = new ArrayList<>();
        
        for (Map.Entry<LocalDate, WeatherData> entry : weatherByDate.entrySet()) {
            LocalDate date = entry.getKey();
            WeatherData weather = entry.getValue();
            BigDecimal daySales = salesByDate.getOrDefault(date, BigDecimal.ZERO);
            
            if (weather.getTempAvg() != null && daySales.compareTo(BigDecimal.ZERO) > 0) {
                temps.add(weather.getTempAvg().doubleValue());
                sales.add(daySales.doubleValue());
                
                if (weather.getPrecipitation() != null) {
                    precipitations.add(weather.getPrecipitation().doubleValue());
                }
                if (weather.getWindSpeed() != null) {
                    windSpeeds.add(weather.getWindSpeed().doubleValue());
                }
            }
        }
        
        if (temps.size() < 30) {
            log.warn("Insufficient data points for two-year sensitivity: {} points", temps.size());
            return null;
        }
        
        WeatherSensitivity sensitivity = new WeatherSensitivity();
        sensitivity.setVegetableId(vegetableId);
        sensitivity.setVegetableName(vegetable.getName());
        sensitivity.setRegionCode(regionCode);
        sensitivity.setLastAnalyzedDate(today);
        sensitivity.setSampleDays(temps.size());
        
        BigDecimal[] tempResult = calculateCorrelationAndSensitivity(temps, sales);
        sensitivity.setTempCorrelation(tempResult[0]);
        sensitivity.setTempSensitivity(tempResult[1]);
        
        if (!precipitations.isEmpty()) {
            double avgPrecipitation = precipitations.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);
            
            if (avgPrecipitation > 5) {
                sensitivity.setPrecipitationCorrelation(BigDecimal.valueOf(0.4));
                sensitivity.setPrecipitationSensitivity(BigDecimal.valueOf(0.3));
            } else {
                sensitivity.setPrecipitationCorrelation(BigDecimal.valueOf(0.2));
                sensitivity.setPrecipitationSensitivity(BigDecimal.valueOf(0.15));
            }
        } else {
            sensitivity.setPrecipitationCorrelation(BigDecimal.valueOf(0.2));
            sensitivity.setPrecipitationSensitivity(BigDecimal.valueOf(0.15));
        }
        
        if (!windSpeeds.isEmpty()) {
            sensitivity.setWindCorrelation(BigDecimal.valueOf(0.15));
            sensitivity.setWindSensitivity(BigDecimal.valueOf(0.1));
        } else {
            sensitivity.setWindCorrelation(BigDecimal.valueOf(0.15));
            sensitivity.setWindSensitivity(BigDecimal.valueOf(0.1));
        }
        
        sensitivity.setHumidityCorrelation(BigDecimal.valueOf(0.25));
        sensitivity.setHumiditySensitivity(BigDecimal.valueOf(0.2));
        
        if (vegetable.getOptimalTempMin() != null) {
            sensitivity.setOptimalTempMin(vegetable.getOptimalTempMin());
        } else {
            sensitivity.setOptimalTempMin(BigDecimal.valueOf(15));
        }
        if (vegetable.getOptimalTempMax() != null) {
            sensitivity.setOptimalTempMax(vegetable.getOptimalTempMax());
        } else {
            sensitivity.setOptimalTempMax(BigDecimal.valueOf(25));
        }
        
        double confidence = 0.5 + (Math.min(temps.size(), 365) / 730.0);
        sensitivity.setConfidenceLevel(BigDecimal.valueOf(Math.min(confidence, 0.95)));
        
        return sensitivity;
    }
    
    private BigDecimal[] calculateCorrelationAndSensitivity(List<Double> x, List<Double> y) {
        if (x.size() != y.size() || x.size() < 2) {
            return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
        }
        
        int n = x.size();
        
        double sumX = 0, sumY = 0, sumXY = 0;
        double sumX2 = 0, sumY2 = 0;
        
        for (int i = 0; i < n; i++) {
            double xi = x.get(i);
            double yi = y.get(i);
            sumX += xi;
            sumY += yi;
            sumXY += xi * yi;
            sumX2 += xi * xi;
            sumY2 += yi * yi;
        }
        
        double avgX = sumX / n;
        double avgY = sumY / n;
        
        double covariance = (sumXY / n) - avgX * avgY;
        double varianceX = (sumX2 / n) - avgX * avgX;
        
        double correlation = 0;
        double denominator = Math.sqrt((n * sumX2 - sumX * sumX) * (n * sumY2 - sumY * sumY));
        if (denominator != 0) {
            correlation = (n * sumXY - sumX * sumY) / denominator;
        }
        
        double sensitivity = 0;
        if (varianceX > 0 && avgY > 0) {
            sensitivity = covariance / varianceX;
            sensitivity = Math.abs(sensitivity) / avgY * 10;
        }
        
        return new BigDecimal[]{
            BigDecimal.valueOf(correlation).setScale(4, RoundingMode.HALF_UP),
            BigDecimal.valueOf(sensitivity).setScale(4, RoundingMode.HALF_UP)
        };
    }
    
    @Transactional
    public ExtremeWeatherAdjustment generateStockAdjustment(WeatherSensitivity sensitivity,
            String weatherEventType, String weatherEventDescription, List<WeatherData> forecastData) {
        
        Long vegetableId = sensitivity.getVegetableId();
        String vegetableName = sensitivity.getVegetableName();
        String regionCode = sensitivity.getRegionCode();
        
        log.info("Generating stock adjustment for {}: weatherType={}", vegetableName, weatherEventType);
        
        BigDecimal currentStock = inventoryLotRepository.sumCurrentQuantityByVegetableId(vegetableId);
        if (currentStock == null) currentStock = BigDecimal.ZERO;
        
        BigDecimal stockAdjustmentPercent = calculateStockAdjustment(
            sensitivity, weatherEventType, forecastData);
        
        BigDecimal purchaseAdjustment = calculatePurchaseAdjustment(
            stockAdjustmentPercent, weatherEventType);
        
        BigDecimal expectedSalesChange = calculateExpectedSalesChange(
            sensitivity, weatherEventType, forecastData);
        
        BigDecimal suggestedAdditionalPurchase = BigDecimal.ZERO;
        if (stockAdjustmentPercent.compareTo(BigDecimal.ZERO) > 0) {
            suggestedAdditionalPurchase = currentStock
                .multiply(stockAdjustmentPercent)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }
        
        ExtremeWeatherAdjustment adjustment = new ExtremeWeatherAdjustment();
        adjustment.setVegetableId(vegetableId);
        adjustment.setVegetableName(vegetableName);
        adjustment.setRegionCode(regionCode);
        adjustment.setWeatherEventType(weatherEventType);
        adjustment.setWeatherEventDescription(weatherEventDescription);
        
        if (!forecastData.isEmpty()) {
            adjustment.setForecastStartDate(forecastData.get(0).getWeatherDate());
            if (forecastData.size() > 1) {
                adjustment.setForecastEndDate(forecastData.get(forecastData.size() - 1).getWeatherDate());
            }
        }
        adjustment.setForecastHours(FORECAST_HOURS);
        
        adjustment.setTempSensitivity(sensitivity.getTempSensitivity());
        adjustment.setPrecipitationSensitivity(sensitivity.getPrecipitationSensitivity());
        adjustment.setWindSensitivity(sensitivity.getWindSensitivity());
        
        adjustment.setSuggestedStockAdjustmentPercent(stockAdjustmentPercent);
        
        if (stockAdjustmentPercent.compareTo(BigDecimal.ZERO) > 0) {
            adjustment.setSuggestedPurchaseIncreasePercent(stockAdjustmentPercent);
            adjustment.setSuggestedPurchaseDecreasePercent(BigDecimal.ZERO);
        } else {
            adjustment.setSuggestedPurchaseIncreasePercent(BigDecimal.ZERO);
            adjustment.setSuggestedPurchaseDecreasePercent(stockAdjustmentPercent.abs());
        }
        
        adjustment.setExpectedSalesChangePercent(expectedSalesChange);
        adjustment.setCurrentStockQuantity(currentStock);
        adjustment.setSuggestedAdditionalPurchase(suggestedAdditionalPurchase);
        adjustment.setConfidenceLevel(sensitivity.getConfidenceLevel());
        
        adjustment.setAdjustmentReason(generateAdjustmentReason(
            vegetableName, weatherEventType, stockAdjustmentPercent, 
            expectedSalesChange, sensitivity));
        
        adjustment.setAdjustmentDate(LocalDate.now());
        adjustment.setStatus("PENDING");
        adjustment.setNotificationSent(false);
        
        return adjustmentRepository.save(adjustment);
    }
    
    private BigDecimal calculateStockAdjustment(WeatherSensitivity sensitivity,
            String weatherEventType, List<WeatherData> forecastData) {
        
        BigDecimal tempSensitivity = sensitivity.getTempSensitivity();
        BigDecimal precipSensitivity = sensitivity.getPrecipitationSensitivity();
        BigDecimal windSensitivity = sensitivity.getWindSensitivity();
        
        if (tempSensitivity == null) tempSensitivity = BigDecimal.ONE;
        if (precipSensitivity == null) precipSensitivity = BigDecimal.ONE;
        if (windSensitivity == null) windSensitivity = BigDecimal.ONE;
        
        BigDecimal adjustment = BigDecimal.ZERO;
        
        switch (weatherEventType) {
            case "EXTREME_HEAT":
                adjustment = tempSensitivity.multiply(BigDecimal.valueOf(15));
                if (adjustment.compareTo(BigDecimal.valueOf(30)) > 0) {
                    adjustment = BigDecimal.valueOf(30);
                }
                break;
                
            case "EXTREME_COLD":
                adjustment = tempSensitivity.multiply(BigDecimal.valueOf(-10));
                if (adjustment.compareTo(BigDecimal.valueOf(-25)) < 0) {
                    adjustment = BigDecimal.valueOf(-25);
                }
                break;
                
            case "HEAVY_RAIN":
            case "HEAVY_RAINSTORM":
                adjustment = precipSensitivity.multiply(BigDecimal.valueOf(-15));
                if (adjustment.compareTo(BigDecimal.valueOf(-30)) < 0) {
                    adjustment = BigDecimal.valueOf(-30);
                }
                break;
                
            case "STRONG_WIND":
                adjustment = windSensitivity.multiply(BigDecimal.valueOf(-8));
                break;
                
            case "MODERATE_RAIN":
                adjustment = precipSensitivity.multiply(BigDecimal.valueOf(-5));
                break;
                
            default:
                adjustment = BigDecimal.ZERO;
        }
        
        return adjustment.setScale(2, RoundingMode.HALF_UP);
    }
    
    private BigDecimal calculatePurchaseAdjustment(BigDecimal stockAdjustment, String weatherEventType) {
        if (stockAdjustment == null) return BigDecimal.ZERO;
        
        if (stockAdjustment.compareTo(BigDecimal.ZERO) > 0) {
            return stockAdjustment.multiply(BigDecimal.valueOf(0.7));
        } else if (stockAdjustment.compareTo(BigDecimal.ZERO) < 0) {
            return stockAdjustment.multiply(BigDecimal.valueOf(0.5));
        }
        
        return BigDecimal.ZERO;
    }
    
    private BigDecimal calculateExpectedSalesChange(WeatherSensitivity sensitivity,
            String weatherEventType, List<WeatherData> forecastData) {
        
        BigDecimal tempSensitivity = sensitivity.getTempSensitivity();
        if (tempSensitivity == null) tempSensitivity = BigDecimal.ONE;
        
        BigDecimal change = BigDecimal.ZERO;
        
        switch (weatherEventType) {
            case "EXTREME_HEAT":
                change = tempSensitivity.multiply(BigDecimal.valueOf(20));
                break;
            case "EXTREME_COLD":
                change = tempSensitivity.multiply(BigDecimal.valueOf(-15));
                break;
            case "HEAVY_RAIN":
            case "HEAVY_RAINSTORM":
                change = BigDecimal.valueOf(-20);
                break;
            case "STRONG_WIND":
                change = BigDecimal.valueOf(-10);
                break;
            case "MODERATE_RAIN":
                change = BigDecimal.valueOf(-10);
                break;
            default:
                change = BigDecimal.ZERO;
        }
        
        return change.setScale(2, RoundingMode.HALF_UP);
    }
    
    private String generateAdjustmentReason(String vegetableName, String weatherEventType,
            BigDecimal stockAdjustment, BigDecimal salesChange, WeatherSensitivity sensitivity) {
        
        String eventDescription = switch (weatherEventType) {
            case "EXTREME_HEAT" -> "极端高温天气";
            case "EXTREME_COLD" -> "极端低温天气";
            case "HEAVY_RAIN" -> "暴雨天气";
            case "HEAVY_RAINSTORM" -> "大暴雨天气";
            case "STRONG_WIND" -> "强风天气";
            case "MODERATE_RAIN" -> "中到大雨天气";
            default -> "特殊天气";
        };
        
        String adjustmentDirection = stockAdjustment.compareTo(BigDecimal.ZERO) > 0 
            ? "增加备货" : "减少备货";
        String salesDirection = salesChange.compareTo(BigDecimal.ZERO) > 0 
            ? "销量可能增加" : "销量可能减少";
        
        return String.format(
            "【极端天气备货调整建议】%s受%s影响，%s%.0f%%。" +
            "基于历史两年数据分析，该蔬菜温度敏感系数为%.2f。" +
            "建议%s%.0f%%，预计%s%.0f%%。请根据实际库存情况及时调整采购计划。",
            vegetableName, eventDescription, salesDirection, 
            salesChange.abs(), sensitivity.getTempSensitivity(),
            adjustmentDirection, stockAdjustment.abs(),
            salesDirection, salesChange.abs()
        );
    }
    
    @Cacheable(value = "extremeWeather", key = "'pendingAdjustments'")
    public List<ExtremeWeatherAdjustment> getPendingAdjustments() {
        return adjustmentRepository.findByNotificationSentFalse();
    }
    
    @Cacheable(value = "extremeWeather", key = "'upcomingAdjustments'")
    public List<ExtremeWeatherAdjustment> getUpcomingAdjustments() {
        return adjustmentRepository.findUpcomingAdjustments(LocalDate.now());
    }
    
    @Transactional
    @CacheEvict(value = "extremeWeather", allEntries = true)
    public void markNotificationSent(Long adjustmentId, String targets) {
        ExtremeWeatherAdjustment adjustment = adjustmentRepository.findById(adjustmentId)
            .orElseThrow(() -> new RuntimeException("Adjustment not found: " + adjustmentId));
        
        adjustment.setNotificationSent(true);
        adjustment.setNotificationSentAt(LocalDateTime.now());
        adjustment.setNotificationTargets(targets);
        
        adjustmentRepository.save(adjustment);
        
        log.info("Notification marked as sent: adjustmentId={}, targets={}", adjustmentId, targets);
    }
    
    @Transactional
    @CacheEvict(value = "extremeWeather", allEntries = true)
    public void acceptAdjustment(Long adjustmentId, String acceptedBy, String resultNotes) {
        ExtremeWeatherAdjustment adjustment = adjustmentRepository.findById(adjustmentId)
            .orElseThrow(() -> new RuntimeException("Adjustment not found: " + adjustmentId));
        
        adjustment.setIsAccepted(true);
        adjustment.setAcceptedAt(LocalDateTime.now());
        adjustment.setAcceptedBy(acceptedBy);
        adjustment.setResultNotes(resultNotes);
        adjustment.setStatus("ACCEPTED");
        
        adjustmentRepository.save(adjustment);
        
        log.info("Adjustment accepted: id={}, by={}", adjustmentId, acceptedBy);
    }
    
    public Map<String, Object> getExtremeWeatherSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        
        long pendingCount = adjustmentRepository.countPendingAdjustments();
        LocalDate today = LocalDate.now();
        
        List<ExtremeWeatherAdjustment> upcoming = adjustmentRepository
            .findUpcomingAdjustments(today);
        
        summary.put("pendingAdjustmentsCount", pendingCount);
        summary.put("upcomingAdjustmentsCount", upcoming.size());
        summary.put("forecastHours", FORECAST_HOURS);
        summary.put("historicalYears", HISTORICAL_YEARS);
        summary.put("lastCheckTime", LocalDateTime.now());
        
        if (!upcoming.isEmpty()) {
            Set<String> eventTypes = upcoming.stream()
                .map(ExtremeWeatherAdjustment::getWeatherEventType)
                .collect(Collectors.toSet());
            
            summary.put("hasExtremeWeather", true);
            summary.put("extremeWeatherTypes", eventTypes);
            summary.put("alertMessage", 
                String.format("未来72小时内有极端天气预警，涉及%d个蔬菜品种的备货调整建议", upcoming.size()));
        } else {
            summary.put("hasExtremeWeather", false);
            summary.put("alertMessage", "未来72小时内无极端天气预警");
        }
        
        return summary;
    }
    
    @Cacheable(value = "extremeWeather", key = "'sensitivitySummary_' + #regionCode")
    public Map<String, Object> getSensitivitySummary(String regionCode) {
        List<WeatherSensitivity> sensitivities = sensitivityRepository.findByRegionCode(regionCode);
        
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("regionCode", regionCode);
        summary.put("totalVegetables", sensitivities.size());
        
        long highSensitivity = sensitivities.stream()
            .filter(s -> s.getTempSensitivity() != null 
                && s.getTempSensitivity().compareTo(BigDecimal.valueOf(HIGH_SENSITIVITY_THRESHOLD)) >= 0)
            .count();
        
        long mediumSensitivity = sensitivities.stream()
            .filter(s -> s.getTempSensitivity() != null 
                && s.getTempSensitivity().compareTo(BigDecimal.valueOf(MEDIUM_SENSITIVITY_THRESHOLD)) >= 0
                && s.getTempSensitivity().compareTo(BigDecimal.valueOf(HIGH_SENSITIVITY_THRESHOLD)) < 0)
            .count();
        
        summary.put("highSensitivityCount", highSensitivity);
        summary.put("mediumSensitivityCount", mediumSensitivity);
        summary.put("highSensitivityThreshold", HIGH_SENSITIVITY_THRESHOLD);
        summary.put("mediumSensitivityThreshold", MEDIUM_SENSITIVITY_THRESHOLD);
        
        return summary;
    }
    
    private static class ExtremeWeatherAnalysis {
        boolean isExtreme = false;
        String eventType;
        String description;
        BigDecimal tempDeviation = BigDecimal.ZERO;
        BigDecimal precipitationLevel = BigDecimal.ZERO;
        BigDecimal windSpeed = BigDecimal.ZERO;
    }
}
