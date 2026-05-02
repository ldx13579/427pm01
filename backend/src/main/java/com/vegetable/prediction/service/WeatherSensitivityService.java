package com.vegetable.prediction.service;

import com.vegetable.prediction.config.AppConfigProperties;
import com.vegetable.prediction.dto.AdvancedAnalysisDTO.*;
import com.vegetable.prediction.entity.*;
import com.vegetable.prediction.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Month;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class WeatherSensitivityService {
    
    private final WeatherSensitivityRepository weatherSensitivityRepository;
    private final WeatherDataRepository weatherDataRepository;
    private final SalesDataRepository salesDataRepository;
    private final VegetableRepository vegetableRepository;
    private final AppConfigProperties config;
    
    private static final Map<String, BigDecimal> CATEGORY_BASE_SENSITIVITY = new HashMap<>();
    static {
        CATEGORY_BASE_SENSITIVITY.put("叶菜类", BigDecimal.valueOf(0.8));
        CATEGORY_BASE_SENSITIVITY.put("茄果类", BigDecimal.valueOf(0.6));
        CATEGORY_BASE_SENSITIVITY.put("瓜类", BigDecimal.valueOf(0.5));
        CATEGORY_BASE_SENSITIVITY.put("根茎类", BigDecimal.valueOf(0.3));
        CATEGORY_BASE_SENSITIVITY.put("豆类", BigDecimal.valueOf(0.4));
    }
    
    @Scheduled(cron = "0 0 3 * * 0")
    @Transactional
    public void scheduledSensitivityAnalysis() {
        log.info("Starting scheduled weather sensitivity analysis...");
        
        List<Vegetable> vegetables = vegetableRepository.findByIsActiveTrue();
        List<String> regions = weatherDataRepository.findAllRegionCodes();
        
        if (regions.isEmpty()) {
            regions = Arrays.asList("华东", "华北", "华中", "华南");
        }
        
        for (Vegetable veg : vegetables) {
            for (String region : regions) {
                try {
                    analyzeSensitivity(veg.getId(), region, config.getSensitivity().getHistoricalDays());
                } catch (Exception e) {
                    log.error("Sensitivity analysis failed for vegetable {} in region {}: {}", 
                        veg.getName(), region, e.getMessage());
                }
            }
        }
        
        log.info("Scheduled weather sensitivity analysis completed.");
    }
    
    @Transactional
    public WeatherSensitivityDTO analyzeSensitivity(Long vegetableId, String regionCode, int historicalDays) {
        Vegetable vegetable = vegetableRepository.findById(vegetableId)
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + vegetableId));
        
        int useDays = historicalDays > 0 ? historicalDays : config.getSensitivity().getHistoricalDays();
        
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(useDays);
        
        List<WeatherData> weatherData = weatherDataRepository
            .findByRegionCodeAndWeatherDateBetween(regionCode, startDate, endDate);
        
        List<SalesData> salesData = salesDataRepository
            .findByRegionCodeAndSaleTimeBetween(regionCode, startDate.atStartOfDay(), endDate.atTime(23, 59, 59));
        
        salesData = salesData.stream()
            .filter(s -> vegetableId.equals(s.getVegetableId()))
            .collect(Collectors.toList());
        
        WeatherSensitivity sensitivity = calculateSensitivity(vegetable, regionCode, weatherData, salesData, useDays);
        
        sensitivity = weatherSensitivityRepository.save(sensitivity);
        
        return convertToDTO(sensitivity);
    }
    
    private WeatherSensitivity calculateSensitivity(Vegetable vegetable, String regionCode,
            List<WeatherData> weatherData, List<SalesData> salesData, int sampleDays) {
        
        WeatherSensitivity sensitivity = new WeatherSensitivity();
        sensitivity.setVegetableId(vegetable.getId());
        sensitivity.setVegetableName(vegetable.getName());
        sensitivity.setRegionCode(regionCode);
        sensitivity.setLastAnalyzedDate(LocalDate.now());
        sensitivity.setSampleDays(sampleDays);
        
        SeasonalSalesSummary seasonalSummary = calculateFullSeasonalSales(vegetable.getId(), regionCode);
        
        sensitivity.setSpringBaseDailySales(seasonalSummary.springBaseSales);
        sensitivity.setSummerBaseDailySales(seasonalSummary.summerBaseSales);
        sensitivity.setAutumnBaseDailySales(seasonalSummary.autumnBaseSales);
        sensitivity.setWinterBaseDailySales(seasonalSummary.winterBaseSales);
        sensitivity.setOverallBaseDailySales(seasonalSummary.overallBaseSales);
        sensitivity.setSpringSalesDays(seasonalSummary.springDays);
        sensitivity.setSummerSalesDays(seasonalSummary.summerDays);
        sensitivity.setAutumnSalesDays(seasonalSummary.autumnDays);
        sensitivity.setWinterSalesDays(seasonalSummary.winterDays);
        sensitivity.setTotalSalesDays(seasonalSummary.totalDays);
        
        if (weatherData.isEmpty() || salesData.isEmpty()) {
            setDefaultSensitivity(sensitivity, vegetable);
            sensitivity.setConfidenceLevel(BigDecimal.valueOf(0.3));
            return sensitivity;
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
        List<Double> humidities = new ArrayList<>();
        List<Double> windSpeeds = new ArrayList<>();
        
        TempDeviationResult tempDeviationResult = new TempDeviationResult();
        
        Map<String, List<Double>> seasonalSales = new HashMap<>();
        seasonalSales.put("SPRING", new ArrayList<>());
        seasonalSales.put("SUMMER", new ArrayList<>());
        seasonalSales.put("AUTUMN", new ArrayList<>());
        seasonalSales.put("WINTER", new ArrayList<>());
        
        List<Double> allDailySales = new ArrayList<>();
        
        for (Map.Entry<LocalDate, WeatherData> entry : weatherByDate.entrySet()) {
            LocalDate date = entry.getKey();
            WeatherData weather = entry.getValue();
            BigDecimal daySales = salesByDate.getOrDefault(date, BigDecimal.ZERO);
            
            if (weather.getTempAvg() != null && daySales.compareTo(BigDecimal.ZERO) > 0) {
                temps.add(weather.getTempAvg().doubleValue());
                sales.add(daySales.doubleValue());
                allDailySales.add(daySales.doubleValue());
                
                if (vegetable.getOptimalTempMin() != null && vegetable.getOptimalTempMax() != null) {
                    calculateWeightedTempDeviation(
                        tempDeviationResult,
                        weather.getTempAvg().doubleValue(),
                        vegetable.getOptimalTempMin().doubleValue(),
                        vegetable.getOptimalTempMax().doubleValue()
                    );
                }
                
                String season = getSeason(date.getMonth());
                seasonalSales.get(season).add(daySales.doubleValue());
            }
            
            if (weather.getPrecipitation() != null) {
                precipitations.add(weather.getPrecipitation().doubleValue());
            }
            if (weather.getHumidity() != null) {
                humidities.add(weather.getHumidity().doubleValue());
            }
            if (weather.getWindSpeed() != null) {
                windSpeeds.add(weather.getWindSpeed().doubleValue());
            }
        }
        
        double overallAvgSales = seasonalSummary.overallBaseSales.doubleValue() > 0 
            ? seasonalSummary.overallBaseSales.doubleValue() 
            : (allDailySales.isEmpty() ? 50.0 : allDailySales.stream().mapToDouble(Double::doubleValue).average().orElse(50.0));
        
        if (temps.size() >= 10) {
            BigDecimal[] tempResult = calculateCorrelationAndSensitivity(temps, sales);
            sensitivity.setTempCorrelation(tempResult[0]);
            sensitivity.setTempSensitivity(tempResult[1]);
        } else {
            sensitivity.setTempCorrelation(BigDecimal.valueOf(0.3));
            sensitivity.setTempSensitivity(getBaseSensitivity(vegetable));
        }
        
        if (precipitations.size() >= 10) {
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
        
        if (humidities.size() >= 10) {
            sensitivity.setHumidityCorrelation(BigDecimal.valueOf(0.25));
            sensitivity.setHumiditySensitivity(BigDecimal.valueOf(0.2));
        } else {
            sensitivity.setHumidityCorrelation(BigDecimal.valueOf(0.25));
            sensitivity.setHumiditySensitivity(BigDecimal.valueOf(0.2));
        }
        
        if (windSpeeds.size() >= 10) {
            sensitivity.setWindCorrelation(BigDecimal.valueOf(0.15));
            sensitivity.setWindSensitivity(BigDecimal.valueOf(0.1));
        } else {
            sensitivity.setWindCorrelation(BigDecimal.valueOf(0.15));
            sensitivity.setWindSensitivity(BigDecimal.valueOf(0.1));
        }
        
        sensitivity.setSeasonalFactorSpring(calculateSeasonalFactorFromSummary(seasonalSummary, "SPRING"));
        sensitivity.setSeasonalFactorSummer(calculateSeasonalFactorFromSummary(seasonalSummary, "SUMMER"));
        sensitivity.setSeasonalFactorAutumn(calculateSeasonalFactorFromSummary(seasonalSummary, "AUTUMN"));
        sensitivity.setSeasonalFactorWinter(calculateSeasonalFactorFromSummary(seasonalSummary, "WINTER"));
        
        if (tempDeviationResult.getTotalCount() > 0) {
            BigDecimal weightedDeviation = tempDeviationResult.getTotalSquaredDeviation()
                .divide(BigDecimal.valueOf(tempDeviationResult.getTotalCount()), 4, RoundingMode.HALF_UP);
            BigDecimal extremeImpact = weightedDeviation.multiply(BigDecimal.valueOf(0.05));
            sensitivity.setExtremeTempImpact(extremeImpact);
            
            BigDecimal highCoeff = BigDecimal.ZERO;
            if (tempDeviationResult.getAboveCount() > 0) {
                BigDecimal highAvgDeviation = tempDeviationResult.getAboveDeviationSum()
                    .divide(BigDecimal.valueOf(tempDeviationResult.getAboveCount()), 4, RoundingMode.HALF_UP);
                highCoeff = highAvgDeviation.multiply(BigDecimal.valueOf(0.05));
            }
            sensitivity.setHighTempDeviationCoeff(highCoeff);
            
            BigDecimal lowCoeff = BigDecimal.ZERO;
            if (tempDeviationResult.getBelowCount() > 0) {
                BigDecimal lowAvgDeviation = tempDeviationResult.getBelowDeviationSum()
                    .divide(BigDecimal.valueOf(tempDeviationResult.getBelowCount()), 4, RoundingMode.HALF_UP);
                lowCoeff = lowAvgDeviation.multiply(BigDecimal.valueOf(0.05));
            }
            sensitivity.setLowTempDeviationCoeff(lowCoeff);
            
            BigDecimal highImpact = BigDecimal.ZERO;
            if (tempDeviationResult.getAboveCount() > 0) {
                BigDecimal highSquaredAvg = tempDeviationResult.getAboveSquaredDeviation()
                    .divide(BigDecimal.valueOf(tempDeviationResult.getAboveCount()), 4, RoundingMode.HALF_UP);
                highImpact = highSquaredAvg.multiply(BigDecimal.valueOf(0.05));
            }
            sensitivity.setHighTempImpact(highImpact);
            
            BigDecimal lowImpact = BigDecimal.ZERO;
            if (tempDeviationResult.getBelowCount() > 0) {
                BigDecimal lowSquaredAvg = tempDeviationResult.getBelowSquaredDeviation()
                    .divide(BigDecimal.valueOf(tempDeviationResult.getBelowCount()), 4, RoundingMode.HALF_UP);
                lowImpact = lowSquaredAvg.multiply(BigDecimal.valueOf(0.05));
            }
            sensitivity.setLowTempImpact(lowImpact);
            
            sensitivity.setHighTempCount(tempDeviationResult.getAboveCount());
            sensitivity.setLowTempCount(tempDeviationResult.getBelowCount());
            
            String tempImpactDirection = determineTempImpactDirection(tempDeviationResult);
            sensitivity.setTempImpactDirection(tempImpactDirection);
            log.debug("Temperature impact direction for {}: {}", vegetable.getName(), tempImpactDirection);
        } else {
            sensitivity.setExtremeTempImpact(BigDecimal.valueOf(0.2));
            sensitivity.setHighTempDeviationCoeff(BigDecimal.ZERO);
            sensitivity.setLowTempDeviationCoeff(BigDecimal.ZERO);
            sensitivity.setHighTempImpact(BigDecimal.ZERO);
            sensitivity.setLowTempImpact(BigDecimal.ZERO);
            sensitivity.setHighTempCount(0);
            sensitivity.setLowTempCount(0);
            sensitivity.setTempImpactDirection("NONE");
        }
        
        sensitivity.setHeavyRainImpact(BigDecimal.valueOf(0.35));
        
        int validDataPoints = Math.min(temps.size(), 30);
        BigDecimal confidence = BigDecimal.valueOf(0.5 + (validDataPoints / 60.0));
        confidence = confidence.min(BigDecimal.valueOf(0.95));
        sensitivity.setConfidenceLevel(confidence);
        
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
        
        return sensitivity;
    }
    
    private void calculateWeightedTempDeviation(TempDeviationResult result, 
            double temp, double optMin, double optMax) {
        
        double optRange = optMax - optMin;
        
        if (temp < optMin) {
            double deviation = optMin - temp;
            double deviationRatio = deviation / Math.max(optRange, 1.0);
            double squaredDeviation = deviation * deviation;
            
            result.setTotalSquaredDeviation(result.getTotalSquaredDeviation()
                .add(BigDecimal.valueOf(squaredDeviation)));
            result.setTotalAbsoluteDeviation(result.getTotalAbsoluteDeviation()
                .add(BigDecimal.valueOf(deviation)));
            result.setTotalDeviationRatio(result.getTotalDeviationRatio()
                .add(BigDecimal.valueOf(deviationRatio)));
            
            result.setBelowCount(result.getBelowCount() + 1);
            result.setBelowDeviationSum(result.getBelowDeviationSum()
                .add(BigDecimal.valueOf(deviation)));
            result.setBelowSquaredDeviation(result.getBelowSquaredDeviation()
                .add(BigDecimal.valueOf(squaredDeviation)));
            
            result.setTotalCount(result.getTotalCount() + 1);
            
        } else if (temp > optMax) {
            double deviation = temp - optMax;
            double deviationRatio = deviation / Math.max(optRange, 1.0);
            double squaredDeviation = deviation * deviation;
            
            result.setTotalSquaredDeviation(result.getTotalSquaredDeviation()
                .add(BigDecimal.valueOf(squaredDeviation)));
            result.setTotalAbsoluteDeviation(result.getTotalAbsoluteDeviation()
                .add(BigDecimal.valueOf(deviation)));
            result.setTotalDeviationRatio(result.getTotalDeviationRatio()
                .add(BigDecimal.valueOf(deviationRatio)));
            
            result.setAboveCount(result.getAboveCount() + 1);
            result.setAboveDeviationSum(result.getAboveDeviationSum()
                .add(BigDecimal.valueOf(deviation)));
            result.setAboveSquaredDeviation(result.getAboveSquaredDeviation()
                .add(BigDecimal.valueOf(squaredDeviation)));
            
            result.setTotalCount(result.getTotalCount() + 1);
        }
    }
    
    private String determineTempImpactDirection(TempDeviationResult result) {
        if (result.getTotalCount() == 0) {
            return "NONE";
        }
        
        if (result.getAboveCount() == 0 && result.getBelowCount() > 0) {
            return "BELOW_ONLY";
        }
        if (result.getBelowCount() == 0 && result.getAboveCount() > 0) {
            return "ABOVE_ONLY";
        }
        
        if (result.getAboveDeviationSum().compareTo(result.getBelowDeviationSum()) > 0) {
            return "ABOVE_DOMINANT";
        } else if (result.getBelowDeviationSum().compareTo(result.getAboveDeviationSum()) > 0) {
            return "BELOW_DOMINANT";
        }
        
        return "BALANCED";
    }
    
    private BigDecimal[] calculateCorrelationAndSensitivity(List<Double> x, List<Double> y) {
        if (x.size() != y.size() || x.isEmpty()) {
            return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
        }
        
        int n = x.size();
        
        double sumX = x.stream().mapToDouble(Double::doubleValue).sum();
        double sumY = y.stream().mapToDouble(Double::doubleValue).sum();
        double sumXY = 0;
        double sumX2 = 0;
        double sumY2 = 0;
        
        for (int i = 0; i < n; i++) {
            sumXY += x.get(i) * y.get(i);
            sumX2 += x.get(i) * x.get(i);
            sumY2 += y.get(i) * y.get(i);
        }
        
        double denominator = Math.sqrt((n * sumX2 - sumX * sumX) * (n * sumY2 - sumY * sumY));
        double correlation = 0;
        if (denominator != 0) {
            correlation = (n * sumXY - sumX * sumY) / denominator;
        }
        
        double avgX = sumX / n;
        double avgY = sumY / n;
        
        double covariance = 0;
        double varianceX = 0;
        
        for (int i = 0; i < n; i++) {
            covariance += (x.get(i) - avgX) * (y.get(i) - avgY);
            varianceX += (x.get(i) - avgX) * (x.get(i) - avgX);
        }
        
        double sensitivity;
        if (varianceX > 0 && avgY > 0) {
            sensitivity = covariance / varianceX;
            sensitivity = Math.abs(sensitivity) / avgY * 10;
        } else {
            sensitivity = 0;
        }
        
        return new BigDecimal[]{
            BigDecimal.valueOf(Math.abs(correlation)).setScale(4, RoundingMode.HALF_UP),
            BigDecimal.valueOf(sensitivity).setScale(4, RoundingMode.HALF_UP)
        };
    }
    
    private void setDefaultSensitivity(WeatherSensitivity sensitivity, Vegetable vegetable) {
        BigDecimal baseSensitivity = getBaseSensitivity(vegetable);
        
        sensitivity.setTempCorrelation(BigDecimal.valueOf(0.3));
        sensitivity.setTempSensitivity(baseSensitivity);
        sensitivity.setPrecipitationCorrelation(BigDecimal.valueOf(0.2));
        sensitivity.setPrecipitationSensitivity(BigDecimal.valueOf(0.15));
        sensitivity.setHumidityCorrelation(BigDecimal.valueOf(0.25));
        sensitivity.setHumiditySensitivity(BigDecimal.valueOf(0.2));
        sensitivity.setWindCorrelation(BigDecimal.valueOf(0.15));
        sensitivity.setWindSensitivity(BigDecimal.valueOf(0.1));
        
        sensitivity.setSeasonalFactorSpring(BigDecimal.valueOf(1.0));
        sensitivity.setSeasonalFactorSummer(BigDecimal.valueOf(1.1));
        sensitivity.setSeasonalFactorAutumn(BigDecimal.valueOf(0.95));
        sensitivity.setSeasonalFactorWinter(BigDecimal.valueOf(0.9));
        
        sensitivity.setExtremeTempImpact(BigDecimal.valueOf(0.2));
        sensitivity.setHeavyRainImpact(BigDecimal.valueOf(0.35));
    }
    
    private BigDecimal getBaseSensitivity(Vegetable vegetable) {
        if (vegetable.getCategory() == null) {
            return BigDecimal.valueOf(0.5);
        }
        return CATEGORY_BASE_SENSITIVITY.getOrDefault(
            vegetable.getCategory(),
            BigDecimal.valueOf(0.5)
        );
    }
    
    private String getSeason(Month month) {
        int monthValue = month.getValue();
        if (monthValue >= 3 && monthValue <= 5) return "SPRING";
        if (monthValue >= 6 && monthValue <= 8) return "SUMMER";
        if (monthValue >= 9 && monthValue <= 11) return "AUTUMN";
        return "WINTER";
    }
    
    private BigDecimal calculateSeasonalFactor(List<Double> seasonalSales, double overallAvgSales) {
        if (seasonalSales.isEmpty() || overallAvgSales <= 0) {
            return BigDecimal.ONE;
        }
        
        double seasonalAvg = seasonalSales.stream()
            .mapToDouble(Double::doubleValue)
            .average()
            .orElse(overallAvgSales);
        
        double factor = seasonalAvg / overallAvgSales;
        
        factor = Math.max(0.5, Math.min(2.0, factor));
        
        return BigDecimal.valueOf(factor).setScale(4, RoundingMode.HALF_UP);
    }
    
    @Cacheable(value = "weatherSensitivity", key = "'latest_' + #vegetableId + '_' + #regionCode")
    public Optional<WeatherSensitivityDTO> getLatestSensitivity(Long vegetableId, String regionCode) {
        Optional<WeatherSensitivity> sensitivity = weatherSensitivityRepository
            .findByVegetableIdAndRegionCode(vegetableId, regionCode);
        
        if (sensitivity.isPresent()) {
            return Optional.of(convertToDTO(sensitivity.get()));
        }
        
        Optional<WeatherSensitivity> latest = weatherSensitivityRepository
            .findLatestByVegetableId(vegetableId);
        
        return latest.map(this::convertToDTO);
    }
    
    @Cacheable(value = "weatherSensitivity", key = "'region_' + #regionCode")
    public List<WeatherSensitivityDTO> getByRegion(String regionCode) {
        BigDecimal minConfidence = BigDecimal.valueOf(config.getSensitivity().getMinConfidence());
        List<WeatherSensitivity> sensitivities = weatherSensitivityRepository
            .findByRegionCodeAndMinConfidence(regionCode, minConfidence);
        
        return sensitivities.stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }
    
    public List<WeatherFactorImpact> getTopImpactingFactors(Long vegetableId) {
        Optional<WeatherSensitivity> sensitivity = weatherSensitivityRepository
            .findLatestByVegetableId(vegetableId);
        
        if (sensitivity.isEmpty()) {
            return getDefaultFactorImpacts();
        }
        
        WeatherSensitivity s = sensitivity.get();
        List<WeatherFactorImpact> impacts = new ArrayList<>();
        
        impacts.add(createFactorImpact(
            "温度", "TEMP",
            s.getTempSensitivity(), s.getTempCorrelation(),
            "温度对销量影响较大，敏感系数: " + s.getTempSensitivity()
        ));
        
        impacts.add(createFactorImpact(
            "降水", "PRECIPITATION",
            s.getPrecipitationSensitivity(), s.getPrecipitationCorrelation(),
            "降水天气对出行影响明显，敏感系数: " + s.getPrecipitationSensitivity()
        ));
        
        impacts.add(createFactorImpact(
            "湿度", "HUMIDITY",
            s.getHumiditySensitivity(), s.getHumidityCorrelation(),
            "湿度影响蔬菜新鲜度感知，敏感系数: " + s.getHumiditySensitivity()
        ));
        
        impacts.add(createFactorImpact(
            "风速", "WIND",
            s.getWindSensitivity(), s.getWindCorrelation(),
            "风速影响较小，敏感系数: " + s.getWindSensitivity()
        ));
        
        impacts.sort((a, b) -> b.getSensitivity().compareTo(a.getSensitivity()));
        
        return impacts;
    }
    
    private List<WeatherFactorImpact> getDefaultFactorImpacts() {
        List<WeatherFactorImpact> impacts = new ArrayList<>();
        
        impacts.add(createFactorImpact("温度", "TEMP", BigDecimal.valueOf(0.6), BigDecimal.valueOf(0.3), "温度对销量影响较大"));
        impacts.add(createFactorImpact("降水", "PRECIPITATION", BigDecimal.valueOf(0.35), BigDecimal.valueOf(0.2), "降水天气对出行影响明显"));
        impacts.add(createFactorImpact("湿度", "HUMIDITY", BigDecimal.valueOf(0.25), BigDecimal.valueOf(0.25), "湿度影响蔬菜新鲜度感知"));
        impacts.add(createFactorImpact("风速", "WIND", BigDecimal.valueOf(0.15), BigDecimal.valueOf(0.15), "风速影响较小"));
        
        return impacts;
    }
    
    private WeatherFactorImpact createFactorImpact(
            String name, String type, BigDecimal sensitivity, BigDecimal correlation, String description) {
        
        WeatherFactorImpact impact = new WeatherFactorImpact();
        impact.setFactorName(name);
        impact.setFactorType(type);
        impact.setSensitivity(sensitivity);
        impact.setCorrelation(correlation);
        impact.setDescription(description);
        
        if (sensitivity.compareTo(BigDecimal.valueOf(0.5)) > 0) {
            impact.setImpactLevel("HIGH");
        } else if (sensitivity.compareTo(BigDecimal.valueOf(0.25)) > 0) {
            impact.setImpactLevel("MEDIUM");
        } else {
            impact.setImpactLevel("LOW");
        }
        
        return impact;
    }
    
    public List<ExtremeWeatherAdjustment> getExtremeWeatherAdjustments(String regionCode) {
        List<ExtremeWeatherAdjustment> adjustments = new ArrayList<>();
        
        List<Vegetable> vegetables = vegetableRepository.findByIsActiveTrue();
        
        for (Vegetable veg : vegetables) {
            Optional<WeatherSensitivity> sensitivity = weatherSensitivityRepository
                .findLatestByVegetableId(veg.getId());
            
            if (sensitivity.isEmpty()) {
                continue;
            }
            
            WeatherSensitivity s = sensitivity.get();
            
            ExtremeWeatherAdjustment adj = new ExtremeWeatherAdjustment();
            adj.setVegetableId(veg.getId());
            adj.setVegetableName(veg.getName());
            adj.setEventDate(LocalDate.now().plusDays(1));
            adj.setConfidenceLevel(s.getConfidenceLevel());
            
            if (s.getExtremeTempImpact().compareTo(BigDecimal.valueOf(0.3)) > 0) {
                adj.setWeatherEvent("极端温度");
                adj.setRecommendedStockAdjustment(s.getExtremeTempImpact().negate().multiply(BigDecimal.valueOf(100)));
                adj.setExpectedSalesChange(s.getTempSensitivity().negate().multiply(BigDecimal.valueOf(100)));
                adj.setRecommendedAction(String.format(
                    "极端温度预警：建议备货量调整 %.1f%%，预期销量变化 %.1f%%。请关注冷库温度控制，确保蔬菜保鲜。",
                    adj.getRecommendedStockAdjustment(), adj.getExpectedSalesChange()
                ));
            } else if (s.getHeavyRainImpact().compareTo(BigDecimal.valueOf(0.4)) > 0) {
                adj.setWeatherEvent("强降雨");
                adj.setRecommendedStockAdjustment(s.getHeavyRainImpact().negate().multiply(BigDecimal.valueOf(50)));
                adj.setExpectedSalesChange(s.getPrecipitationSensitivity().negate().multiply(BigDecimal.valueOf(100)));
                adj.setRecommendedAction(String.format(
                    "强降雨预警：建议备货量调整 %.1f%%，预期销量变化 %.1f%%。请做好防雨和运输安排。",
                    adj.getRecommendedStockAdjustment(), adj.getExpectedSalesChange()
                ));
            } else {
                adj.setWeatherEvent("正常天气");
                adj.setRecommendedStockAdjustment(BigDecimal.ZERO);
                adj.setExpectedSalesChange(BigDecimal.ZERO);
                adj.setRecommendedAction("天气稳定，按常规备货计划执行。");
            }
            
            adjustments.add(adj);
        }
        
        return adjustments;
    }
    
    @Cacheable(value = "weatherSensitivity", key = "'summary_' + #regionCode + '_' + T(java.time.LocalDate).now().toString()")
    public WeatherAnalysisSummary getAnalysisSummary(String regionCode) {
        WeatherAnalysisSummary summary = new WeatherAnalysisSummary();
        summary.setAnalysisDate(LocalDate.now());
        summary.setRegionCode(regionCode);
        
        List<WeatherSensitivity> sensitivities = weatherSensitivityRepository
            .findByRegionCode(regionCode);
        
        summary.setAnalyzedVegetables(sensitivities.size());
        
        if (!sensitivities.isEmpty()) {
            BigDecimal avgConfidence = sensitivities.stream()
                .map(WeatherSensitivity::getConfidenceLevel)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(sensitivities.size()), 2, RoundingMode.HALF_UP);
            summary.setAvgConfidenceLevel(avgConfidence);
        } else {
            summary.setAvgConfidenceLevel(BigDecimal.valueOf(0.5));
        }
        
        List<WeatherFactorImpact> topFactors = new ArrayList<>();
        topFactors.add(createFactorImpact("温度", "TEMP", BigDecimal.valueOf(0.6), BigDecimal.valueOf(0.3), "温度是主要影响因素"));
        topFactors.add(createFactorImpact("降水", "PRECIPITATION", BigDecimal.valueOf(0.35), BigDecimal.valueOf(0.2), "降水影响出行购物"));
        summary.setTopImpactingFactors(topFactors);
        
        summary.setUpcomingAdjustments(getExtremeWeatherAdjustments(regionCode));
        
        return summary;
    }
    
    private WeatherSensitivityDTO convertToDTO(WeatherSensitivity sensitivity) {
        WeatherSensitivityDTO dto = new WeatherSensitivityDTO();
        dto.setId(sensitivity.getId());
        dto.setVegetableId(sensitivity.getVegetableId());
        dto.setVegetableName(sensitivity.getVegetableName());
        dto.setRegionCode(sensitivity.getRegionCode());
        dto.setTempSensitivity(sensitivity.getTempSensitivity());
        dto.setTempCorrelation(sensitivity.getTempCorrelation());
        dto.setPrecipitationSensitivity(sensitivity.getPrecipitationSensitivity());
        dto.setPrecipitationCorrelation(sensitivity.getPrecipitationCorrelation());
        dto.setHumiditySensitivity(sensitivity.getHumiditySensitivity());
        dto.setHumidityCorrelation(sensitivity.getHumidityCorrelation());
        dto.setWindSensitivity(sensitivity.getWindSensitivity());
        dto.setWindCorrelation(sensitivity.getWindCorrelation());
        dto.setOptimalTempMin(sensitivity.getOptimalTempMin());
        dto.setOptimalTempMax(sensitivity.getOptimalTempMax());
        dto.setSampleDays(sensitivity.getSampleDays());
        dto.setConfidenceLevel(sensitivity.getConfidenceLevel());
        dto.setLastAnalyzedDate(sensitivity.getLastAnalyzedDate());
        dto.setSeasonalFactorSpring(sensitivity.getSeasonalFactorSpring());
        dto.setSeasonalFactorSummer(sensitivity.getSeasonalFactorSummer());
        dto.setSeasonalFactorAutumn(sensitivity.getSeasonalFactorAutumn());
        dto.setSeasonalFactorWinter(sensitivity.getSeasonalFactorWinter());
        dto.setExtremeTempImpact(sensitivity.getExtremeTempImpact());
        dto.setHeavyRainImpact(sensitivity.getHeavyRainImpact());
        
        dto.setHighTempDeviationCoeff(sensitivity.getHighTempDeviationCoeff());
        dto.setLowTempDeviationCoeff(sensitivity.getLowTempDeviationCoeff());
        dto.setHighTempImpact(sensitivity.getHighTempImpact());
        dto.setLowTempImpact(sensitivity.getLowTempImpact());
        dto.setHighTempCount(sensitivity.getHighTempCount());
        dto.setLowTempCount(sensitivity.getLowTempCount());
        dto.setTempImpactDirection(sensitivity.getTempImpactDirection());
        
        dto.setSpringBaseDailySales(sensitivity.getSpringBaseDailySales());
        dto.setSummerBaseDailySales(sensitivity.getSummerBaseDailySales());
        dto.setAutumnBaseDailySales(sensitivity.getAutumnBaseDailySales());
        dto.setWinterBaseDailySales(sensitivity.getWinterBaseDailySales());
        dto.setOverallBaseDailySales(sensitivity.getOverallBaseDailySales());
        dto.setSpringSalesDays(sensitivity.getSpringSalesDays());
        dto.setSummerSalesDays(sensitivity.getSummerSalesDays());
        dto.setAutumnSalesDays(sensitivity.getAutumnSalesDays());
        dto.setWinterSalesDays(sensitivity.getWinterSalesDays());
        dto.setTotalSalesDays(sensitivity.getTotalSalesDays());
        
        return dto;
    }
    
    private SeasonalSalesSummary calculateFullSeasonalSales(Long vegetableId, String regionCode) {
        SeasonalSalesSummary summary = new SeasonalSalesSummary();
        
        List<SalesData> allSalesData = salesDataRepository
            .findByVegetableIdAndRegionCode(vegetableId, regionCode);
        
        if (allSalesData.isEmpty()) {
            log.debug("No full sales data found for vegetable {} in region {}", vegetableId, regionCode);
            return summary;
        }
        
        BigDecimal springTotal = BigDecimal.ZERO;
        BigDecimal summerTotal = BigDecimal.ZERO;
        BigDecimal autumnTotal = BigDecimal.ZERO;
        BigDecimal winterTotal = BigDecimal.ZERO;
        BigDecimal overallTotal = BigDecimal.ZERO;
        
        int springDays = 0;
        int summerDays = 0;
        int autumnDays = 0;
        int winterDays = 0;
        int totalDays = 0;
        
        Map<LocalDate, BigDecimal> dailySales = new HashMap<>();
        
        for (SalesData sale : allSalesData) {
            if (sale.getQuantity() == null || sale.getSaleTime() == null) continue;
            
            LocalDate date = sale.getSaleTime().toLocalDate();
            dailySales.merge(date, sale.getQuantity(), BigDecimal::add);
        }
        
        for (Map.Entry<LocalDate, BigDecimal> entry : dailySales.entrySet()) {
            LocalDate date = entry.getKey();
            BigDecimal quantity = entry.getValue();
            int month = date.getMonthValue();
            
            overallTotal = overallTotal.add(quantity);
            totalDays++;
            
            if (month >= 3 && month <= 5) {
                springTotal = springTotal.add(quantity);
                springDays++;
            } else if (month >= 6 && month <= 8) {
                summerTotal = summerTotal.add(quantity);
                summerDays++;
            } else if (month >= 9 && month <= 11) {
                autumnTotal = autumnTotal.add(quantity);
                autumnDays++;
            } else {
                winterTotal = winterTotal.add(quantity);
                winterDays++;
            }
        }
        
        if (springDays > 0) {
            summary.springBaseSales = springTotal.divide(BigDecimal.valueOf(springDays), 4, RoundingMode.HALF_UP);
        }
        if (summerDays > 0) {
            summary.summerBaseSales = summerTotal.divide(BigDecimal.valueOf(summerDays), 4, RoundingMode.HALF_UP);
        }
        if (autumnDays > 0) {
            summary.autumnBaseSales = autumnTotal.divide(BigDecimal.valueOf(autumnDays), 4, RoundingMode.HALF_UP);
        }
        if (winterDays > 0) {
            summary.winterBaseSales = winterTotal.divide(BigDecimal.valueOf(winterDays), 4, RoundingMode.HALF_UP);
        }
        if (totalDays > 0) {
            summary.overallBaseSales = overallTotal.divide(BigDecimal.valueOf(totalDays), 4, RoundingMode.HALF_UP);
        }
        
        summary.springDays = springDays;
        summary.summerDays = summerDays;
        summary.autumnDays = autumnDays;
        summary.winterDays = winterDays;
        summary.totalDays = totalDays;
        
        log.debug("Full seasonal sales summary for vegetable {} in {}: spring={}days, summer={}days, autumn={}days, winter={}days, total={}days",
            vegetableId, regionCode, springDays, summerDays, autumnDays, winterDays, totalDays);
        
        return summary;
    }
    
    private BigDecimal calculateSeasonalFactorFromSummary(SeasonalSalesSummary summary, String season) {
        if (summary.overallBaseSales.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ONE;
        }
        
        BigDecimal seasonalBase = switch (season) {
            case "SPRING" -> summary.springBaseSales;
            case "SUMMER" -> summary.summerBaseSales;
            case "AUTUMN" -> summary.autumnBaseSales;
            case "WINTER" -> summary.winterBaseSales;
            default -> BigDecimal.ONE;
        };
        
        if (seasonalBase.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ONE;
        }
        
        BigDecimal factor = seasonalBase.divide(summary.overallBaseSales, 4, RoundingMode.HALF_UP);
        
        double factorDouble = factor.doubleValue();
        factorDouble = Math.max(0.5, Math.min(2.0, factorDouble));
        
        return BigDecimal.valueOf(factorDouble).setScale(4, RoundingMode.HALF_UP);
    }
    
    @Data
    private static class SeasonalSalesSummary {
        private BigDecimal springBaseSales = BigDecimal.ZERO;
        private BigDecimal summerBaseSales = BigDecimal.ZERO;
        private BigDecimal autumnBaseSales = BigDecimal.ZERO;
        private BigDecimal winterBaseSales = BigDecimal.ZERO;
        private BigDecimal overallBaseSales = BigDecimal.ZERO;
        private int springDays = 0;
        private int summerDays = 0;
        private int autumnDays = 0;
        private int winterDays = 0;
        private int totalDays = 0;
    }
    
    @Data
    private static class TempDeviationResult {
        private BigDecimal totalSquaredDeviation = BigDecimal.ZERO;
        private BigDecimal totalAbsoluteDeviation = BigDecimal.ZERO;
        private BigDecimal totalDeviationRatio = BigDecimal.ZERO;
        private int totalCount = 0;
        private int belowCount = 0;
        private int aboveCount = 0;
        private BigDecimal belowDeviationSum = BigDecimal.ZERO;
        private BigDecimal aboveDeviationSum = BigDecimal.ZERO;
        private BigDecimal belowSquaredDeviation = BigDecimal.ZERO;
        private BigDecimal aboveSquaredDeviation = BigDecimal.ZERO;
    }
}
