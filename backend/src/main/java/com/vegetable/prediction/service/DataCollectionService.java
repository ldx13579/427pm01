package com.vegetable.prediction.service;

import com.vegetable.prediction.entity.MarketPrice;
import com.vegetable.prediction.entity.SalesData;
import com.vegetable.prediction.entity.WeatherData;
import com.vegetable.prediction.entity.HolidayInfo;
import com.vegetable.prediction.entity.LogisticsCost;
import com.vegetable.prediction.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataCollectionService {
    
    private final MarketPriceRepository marketPriceRepository;
    private final SalesDataRepository salesDataRepository;
    private final WeatherDataRepository weatherDataRepository;
    private final HolidayInfoRepository holidayInfoRepository;
    private final LogisticsCostRepository logisticsCostRepository;
    private final VegetableRepository vegetableRepository;
    
    private final Random random = new Random();
    private static final List<String> MARKETS = Arrays.asList(
        "北京新发地", "上海江桥", "广州江南", "深圳布吉", "杭州勾庄"
    );
    private static final List<String> REGIONS = Arrays.asList(
        "华北", "华东", "华南", "华中", "西南", "西北", "东北"
    );
    private static final List<String> CHANNELS = Arrays.asList(
        "线上商城", "线下门店", "批发市场", "团购平台", "企业采购"
    );
    private static final List<String> WEATHER_CONDITIONS = Arrays.asList(
        "晴", "多云", "阴", "小雨", "中雨", "大雨", "雷阵雨", "小雪", "晴转多云"
    );
    
    private static final int DAILY_SALES_RECORDS_PER_VEGETABLE = 50;
    
    private static final Map<String, Map<String, Object>> REGION_BASELINE = new HashMap<>();
    static {
        Map<String, Object> northChina = new HashMap<>();
        northChina.put("baseTemp", 15);
        northChina.put("baseHumidity", 45);
        northChina.put("logisticsCostPerKg", 0.8);
        REGION_BASELINE.put("华北", northChina);
        
        Map<String, Object> eastChina = new HashMap<>();
        eastChina.put("baseTemp", 20);
        eastChina.put("baseHumidity", 65);
        eastChina.put("logisticsCostPerKg", 0.6);
        REGION_BASELINE.put("华东", eastChina);
        
        Map<String, Object> southChina = new HashMap<>();
        southChina.put("baseTemp", 25);
        southChina.put("baseHumidity", 75);
        southChina.put("logisticsCostPerKg", 0.5);
        REGION_BASELINE.put("华南", southChina);
        
        Map<String, Object> centralChina = new HashMap<>();
        centralChina.put("baseTemp", 18);
        centralChina.put("baseHumidity", 55);
        centralChina.put("logisticsCostPerKg", 0.7);
        REGION_BASELINE.put("华中", centralChina);
        
        Map<String, Object> southwestChina = new HashMap<>();
        southwestChina.put("baseTemp", 22);
        southwestChina.put("baseHumidity", 70);
        southwestChina.put("logisticsCostPerKg", 0.9);
        REGION_BASELINE.put("西南", southwestChina);
        
        Map<String, Object> northwestChina = new HashMap<>();
        northwestChina.put("baseTemp", 12);
        northwestChina.put("baseHumidity", 35);
        northwestChina.put("logisticsCostPerKg", 1.2);
        REGION_BASELINE.put("西北", northwestChina);
        
        Map<String, Object> northeastChina = new HashMap<>();
        northeastChina.put("baseTemp", 10);
        northeastChina.put("baseHumidity", 40);
        northeastChina.put("logisticsCostPerKg", 1.0);
        REGION_BASELINE.put("东北", northeastChina);
    }
    
    private static final Map<Integer, Double> TIME_SLOT_WEIGHTS = new LinkedHashMap<>();
    static {
        TIME_SLOT_WEIGHTS.put(6, 0.02);
        TIME_SLOT_WEIGHTS.put(7, 0.05);
        TIME_SLOT_WEIGHTS.put(8, 0.08);
        TIME_SLOT_WEIGHTS.put(9, 0.06);
        TIME_SLOT_WEIGHTS.put(10, 0.05);
        TIME_SLOT_WEIGHTS.put(11, 0.07);
        TIME_SLOT_WEIGHTS.put(12, 0.12);
        TIME_SLOT_WEIGHTS.put(13, 0.08);
        TIME_SLOT_WEIGHTS.put(14, 0.05);
        TIME_SLOT_WEIGHTS.put(15, 0.05);
        TIME_SLOT_WEIGHTS.put(16, 0.06);
        TIME_SLOT_WEIGHTS.put(17, 0.08);
        TIME_SLOT_WEIGHTS.put(18, 0.10);
        TIME_SLOT_WEIGHTS.put(19, 0.08);
        TIME_SLOT_WEIGHTS.put(20, 0.05);
    }
    
    @Scheduled(cron = "${app.data-collection.schedule:0 0 6 * * ?}")
    public void scheduledDataCollection() {
        log.info("Starting scheduled data collection...");
        collectAllData();
        log.info("Scheduled data collection completed.");
    }
    
    @Transactional
    public void collectAllData() {
        collectMarketPrices();
        collectSalesData();
        collectWeatherData();
        collectHolidayInfo();
        collectLogisticsCost();
        cleanData();
    }
    
    @Transactional
    public void collectMarketPrices() {
        log.info("Collecting market prices...");
        LocalDate today = LocalDate.now();
        
        vegetableRepository.findByIsActiveTrue().forEach(veg -> {
            MARKETS.forEach(market -> {
                Optional<MarketPrice> existing = marketPriceRepository
                    .findByVegetableIdAndMarketAndPriceDate(veg.getId(), market, today);
                
                if (existing.isEmpty()) {
                    MarketPrice price = generateMockMarketPrice(veg.getId(), market, today);
                    marketPriceRepository.save(price);
                }
            });
        });
        log.info("Market prices collection completed.");
    }
    
    @Transactional
    public void collectSalesData() {
        log.info("Collecting sales data...");
        LocalDate today = LocalDate.now();
        
        vegetableRepository.findByIsActiveTrue().forEach(veg -> {
            List<Map<String, Object>> historicalStats = calculateHistoricalSalesStats(veg.getId(), today);
            BigDecimal historicalAvgQuantity = getHistoricalAvgQuantity(historicalStats);
            BigDecimal historicalAvgPrice = getHistoricalAvgPrice(historicalStats);
            
            boolean isWeekend = today.getDayOfWeek() == DayOfWeek.SATURDAY || 
                               today.getDayOfWeek() == DayOfWeek.SUNDAY;
            
            double dayMultiplier = isWeekend ? 1.3 : 1.0;
            
            int totalRecords = DAILY_SALES_RECORDS_PER_VEGETABLE;
            
            List<Map.Entry<Integer, Double>> timeSlots = new ArrayList<>(TIME_SLOT_WEIGHTS.entrySet());
            
            for (int i = 0; i < totalRecords; i++) {
                double randomValue = random.nextDouble();
                double cumulative = 0.0;
                int selectedHour = 12;
                
                for (Map.Entry<Integer, Double> slot : timeSlots) {
                    cumulative += slot.getValue();
                    if (randomValue <= cumulative) {
                        selectedHour = slot.getKey();
                        break;
                    }
                }
                
                int minute = random.nextInt(60);
                
                LocalDateTime saleTime = today.atTime(selectedHour, minute);
                
                SalesData sales = generateUniformSalesData(
                    veg.getId(), 
                    saleTime, 
                    historicalAvgQuantity,
                    historicalAvgPrice,
                    dayMultiplier
                );
                salesDataRepository.save(sales);
            }
        });
        log.info("Sales data collection completed. Generated {} records per vegetable.", DAILY_SALES_RECORDS_PER_VEGETABLE);
    }
    
    private List<Map<String, Object>> calculateHistoricalSalesStats(Long vegetableId, LocalDate today) {
        List<Map<String, Object>> stats = new ArrayList<>();
        
        LocalDateTime endTime = today.atStartOfDay();
        LocalDateTime startTime = endTime.minusDays(30);
        
        List<SalesData> historicalData = salesDataRepository
            .findByVegetableIdAndSaleTimeBetween(vegetableId, startTime, endTime);
        
        if (!historicalData.isEmpty()) {
            Map<String, Object> stat = new HashMap<>();
            
            BigDecimal totalQuantity = historicalData.stream()
                .map(SalesData::getQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            BigDecimal totalAmount = historicalData.stream()
                .map(SalesData::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            long validCount = historicalData.stream()
                .filter(s -> s.getQuantity() != null && s.getQuantity().compareTo(BigDecimal.ZERO) > 0)
                .count();
            
            stat.put("totalQuantity", totalQuantity);
            stat.put("totalAmount", totalAmount);
            stat.put("recordCount", validCount);
            
            stats.add(stat);
        }
        
        return stats;
    }
    
    private BigDecimal getHistoricalAvgQuantity(List<Map<String, Object>> stats) {
        if (stats.isEmpty()) {
            return BigDecimal.valueOf(10.0);
        }
        
        Map<String, Object> stat = stats.get(0);
        BigDecimal totalQuantity = (BigDecimal) stat.getOrDefault("totalQuantity", BigDecimal.ZERO);
        long count = ((Number) stat.getOrDefault("recordCount", 1L)).longValue();
        
        if (count == 0) {
            return BigDecimal.valueOf(10.0);
        }
        
        return totalQuantity.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }
    
    private BigDecimal getHistoricalAvgPrice(List<Map<String, Object>> stats) {
        if (stats.isEmpty()) {
            return BigDecimal.valueOf(5.0);
        }
        
        Map<String, Object> stat = stats.get(0);
        BigDecimal totalAmount = (BigDecimal) stat.getOrDefault("totalAmount", BigDecimal.ZERO);
        BigDecimal totalQuantity = (BigDecimal) stat.getOrDefault("totalQuantity", BigDecimal.ZERO);
        
        if (totalQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.valueOf(5.0);
        }
        
        return totalAmount.divide(totalQuantity, 2, RoundingMode.HALF_UP);
    }
    
    private SalesData generateUniformSalesData(Long vegetableId, LocalDateTime saleTime, 
            BigDecimal baseQuantity, BigDecimal basePrice, double dayMultiplier) {
        
        SalesData sales = new SalesData();
        sales.setVegetableId(vegetableId);
        sales.setSaleTime(saleTime);
        
        double quantityVariation = 0.7 + random.nextDouble() * 0.6;
        BigDecimal quantity = baseQuantity.multiply(BigDecimal.valueOf(quantityVariation))
            .multiply(BigDecimal.valueOf(dayMultiplier));
        
        double priceVariation = 0.9 + random.nextDouble() * 0.2;
        BigDecimal unitPrice = basePrice.multiply(BigDecimal.valueOf(priceVariation));
        
        sales.setQuantity(quantity.setScale(2, RoundingMode.HALF_UP));
        sales.setUnitPrice(unitPrice.setScale(2, RoundingMode.HALF_UP));
        sales.setAmount(quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP));
        sales.setUnit("公斤");
        
        Map<String, Double> channelWeights = new HashMap<>();
        channelWeights.put("线上商城", 0.25);
        channelWeights.put("线下门店", 0.30);
        channelWeights.put("批发市场", 0.20);
        channelWeights.put("团购平台", 0.15);
        channelWeights.put("企业采购", 0.10);
        
        String channel = selectByWeight(channelWeights);
        sales.setChannelCode(channel);
        sales.setChannelName(channel);
        
        Map<String, Double> regionWeights = new HashMap<>();
        regionWeights.put("华北", 0.20);
        regionWeights.put("华东", 0.25);
        regionWeights.put("华南", 0.20);
        regionWeights.put("华中", 0.15);
        regionWeights.put("西南", 0.10);
        regionWeights.put("西北", 0.05);
        regionWeights.put("东北", 0.05);
        
        String region = selectByWeight(regionWeights);
        sales.setRegionCode(region);
        sales.setRegionName(region);
        
        if ("线上商城".equals(channel) || "团购平台".equals(channel)) {
            sales.setIsPromotion(random.nextDouble() < 0.25);
        } else {
            sales.setIsPromotion(random.nextDouble() < 0.10);
        }
        
        sales.setDataSource("模拟数据");
        
        return sales;
    }
    
    private String selectByWeight(Map<String, Double> weights) {
        double total = weights.values().stream().mapToDouble(Double::doubleValue).sum();
        double randomValue = random.nextDouble() * total;
        double cumulative = 0.0;
        
        for (Map.Entry<String, Double> entry : weights.entrySet()) {
            cumulative += entry.getValue();
            if (randomValue <= cumulative) {
                return entry.getKey();
            }
        }
        
        return weights.keySet().iterator().next();
    }
    
    @Transactional
    public void collectWeatherData() {
        log.info("Collecting weather data...");
        LocalDate today = LocalDate.now();
        
        REGIONS.forEach(region -> {
            Optional<WeatherData> existing = weatherDataRepository
                .findByRegionCodeAndWeatherDate(region, today);
            
            if (existing.isEmpty()) {
                WeatherData weather = generateMockWeatherData(region, today);
                weatherDataRepository.save(weather);
            }
        });
        log.info("Weather data collection completed.");
    }
    
    @Transactional
    public void collectHolidayInfo() {
        log.info("Collecting holiday info...");
        LocalDate startDate = LocalDate.now();
        LocalDate endDate = startDate.plusDays(30);
        
        for (LocalDate date = startDate; date.isBefore(endDate); date = date.plusDays(1)) {
            if (holidayInfoRepository.findByHolidayDate(date).isEmpty()) {
                HolidayInfo holiday = generateMockHolidayInfo(date);
                holidayInfoRepository.save(holiday);
            }
        }
        log.info("Holiday info collection completed.");
    }
    
    @Transactional
    public void collectLogisticsCost() {
        log.info("Collecting logistics cost...");
        LocalDate today = LocalDate.now();
        
        for (String origin : REGIONS) {
            for (String dest : REGIONS) {
                if (!origin.equals(dest)) {
                    List<LogisticsCost> existing = logisticsCostRepository
                        .findByOriginRegionAndDestRegionAndCostDateBetween(origin, dest, today, today);
                    
                    if (existing.isEmpty()) {
                        LogisticsCost cost = generateMockLogisticsCost(origin, dest, today);
                        logisticsCostRepository.save(cost);
                    }
                }
            }
        }
        log.info("Logistics cost collection completed.");
    }
    
    @Transactional
    public void cleanData() {
        log.info("Starting data cleaning process...");
        cleanMarketPrices();
        cleanWeatherData();
        cleanLogisticsCost();
        log.info("Data cleaning completed.");
    }
    
    private void cleanMarketPrices() {
        List<MarketPrice> uncleaned = marketPriceRepository.findUncleanedData();
        uncleaned.forEach(price -> {
            List<String> issues = new ArrayList<>();
            
            if (price.getAvgPrice() == null) {
                if (price.getClosingPrice() != null) {
                    price.setAvgPrice(price.getClosingPrice());
                } else if (price.getOpeningPrice() != null) {
                    price.setAvgPrice(price.getOpeningPrice());
                } else {
                    BigDecimal marketAvg = calculateMarketAveragePrice(
                        price.getVegetableId(), 
                        price.getPriceDate()
                    );
                    issues.add("Missing price data, using market average");
                    price.setAvgPrice(marketAvg);
                }
            }
            
            if (price.getHighestPrice() == null) {
                price.setHighestPrice(price.getAvgPrice().multiply(BigDecimal.valueOf(1.1)));
            }
            if (price.getLowestPrice() == null) {
                price.setLowestPrice(price.getAvgPrice().multiply(BigDecimal.valueOf(0.9)));
            }
            
            BigDecimal historicalAvg = calculateHistoricalAveragePrice(
                price.getVegetableId(), 
                price.getPriceDate(),
                7
            );
            
            if (historicalAvg != null && historicalAvg.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal ratio = price.getAvgPrice().divide(historicalAvg, 4, RoundingMode.HALF_UP);
                
                if (ratio.compareTo(BigDecimal.valueOf(0.5)) < 0 || 
                    ratio.compareTo(BigDecimal.valueOf(2.0)) > 0) {
                    issues.add("Abnormal price value (" + ratio + "), corrected to historical avg");
                    price.setAvgPrice(historicalAvg);
                    price.setHighestPrice(historicalAvg.multiply(BigDecimal.valueOf(1.1)));
                    price.setLowestPrice(historicalAvg.multiply(BigDecimal.valueOf(0.9)));
                }
            }
            
            if (price.getAvgPrice().compareTo(BigDecimal.ZERO) <= 0) {
                issues.add("Zero or negative price, set to default");
                price.setAvgPrice(BigDecimal.valueOf(5.0));
            }
            
            price.setIsCleaned(true);
            if (!issues.isEmpty()) {
                price.setCleaningNotes(String.join("; ", issues));
            }
            marketPriceRepository.save(price);
        });
    }
    
    private void cleanWeatherData() {
        LocalDate startDate = LocalDate.now().minusDays(7);
        List<String> regionCodes = weatherDataRepository.findAllRegionCodes();
        
        for (String region : regionCodes) {
            List<WeatherData> recentWeather = weatherDataRepository
                .findByRegionCodeAndWeatherDateBetween(region, startDate, LocalDate.now());
            
            recentWeather.stream()
                .filter(w -> !w.getIsCleaned())
                .forEach(weather -> {
                    List<String> issues = new ArrayList<>();
                    Map<String, Object> baseline = REGION_BASELINE.getOrDefault(
                        region, 
                        new HashMap<>()
                    );
                    
                    int baseTemp = (Integer) baseline.getOrDefault("baseTemp", 20);
                    int baseHumidity = (Integer) baseline.getOrDefault("baseHumidity", 50);
                    
                    if (weather.getTempAvg() == null) {
                        if (weather.getTempHigh() != null && weather.getTempLow() != null) {
                            weather.setTempAvg(
                                weather.getTempHigh().add(weather.getTempLow())
                                    .divide(BigDecimal.valueOf(2), 1, RoundingMode.HALF_UP)
                            );
                        } else {
                            issues.add("Missing avg temp, using region baseline");
                            weather.setTempAvg(BigDecimal.valueOf(baseTemp));
                        }
                    }
                    
                    if (weather.getTempHigh() == null) {
                        if (weather.getTempAvg() != null) {
                            weather.setTempHigh(
                                weather.getTempAvg().add(BigDecimal.valueOf(5))
                            );
                        } else {
                            weather.setTempHigh(BigDecimal.valueOf(baseTemp + 5));
                        }
                    }
                    
                    if (weather.getTempLow() == null) {
                        if (weather.getTempAvg() != null) {
                            weather.setTempLow(
                                weather.getTempAvg().subtract(BigDecimal.valueOf(5))
                            );
                        } else {
                            weather.setTempLow(BigDecimal.valueOf(baseTemp - 5));
                        }
                    }
                    
                    if (weather.getTempAvg().compareTo(BigDecimal.valueOf(-40)) < 0 ||
                        weather.getTempAvg().compareTo(BigDecimal.valueOf(50)) > 0) {
                        issues.add("Abnormal temperature, corrected to baseline");
                        weather.setTempAvg(BigDecimal.valueOf(baseTemp));
                        weather.setTempHigh(BigDecimal.valueOf(baseTemp + 5));
                        weather.setTempLow(BigDecimal.valueOf(baseTemp - 5));
                    }
                    
                    if (weather.getHumidity() == null) {
                        issues.add("Missing humidity, using region baseline");
                        weather.setHumidity(BigDecimal.valueOf(baseHumidity));
                    } else if (weather.getHumidity().compareTo(BigDecimal.ZERO) < 0 ||
                               weather.getHumidity().compareTo(BigDecimal.valueOf(100)) > 0) {
                        issues.add("Abnormal humidity, corrected to baseline");
                        weather.setHumidity(BigDecimal.valueOf(baseHumidity));
                    }
                    
                    if (weather.getWindSpeed() == null) {
                        weather.setWindSpeed(BigDecimal.valueOf(5.0));
                    } else if (weather.getWindSpeed().compareTo(BigDecimal.ZERO) < 0 ||
                               weather.getWindSpeed().compareTo(BigDecimal.valueOf(200)) > 0) {
                        issues.add("Abnormal wind speed, set to default");
                        weather.setWindSpeed(BigDecimal.valueOf(5.0));
                    }
                    
                    if (weather.getPrecipitation() == null) {
                        weather.setPrecipitation(BigDecimal.ZERO);
                    } else if (weather.getPrecipitation().compareTo(BigDecimal.ZERO) < 0 ||
                               weather.getPrecipitation().compareTo(BigDecimal.valueOf(500)) > 0) {
                        issues.add("Abnormal precipitation, set to zero");
                        weather.setPrecipitation(BigDecimal.ZERO);
                    }
                    
                    if (weather.getWeatherCondition() == null || 
                        weather.getWeatherCondition().trim().isEmpty()) {
                        weather.setWeatherCondition("晴");
                    }
                    
                    weather.setIsCleaned(true);
                    if (!issues.isEmpty()) {
                        log.info("Weather data cleaned for {} on {}: {}", 
                            region, weather.getWeatherDate(), String.join("; ", issues));
                    }
                    weatherDataRepository.save(weather);
                });
        }
    }
    
    private void cleanLogisticsCost() {
        LocalDate startDate = LocalDate.now().minusDays(7);
        
        for (String origin : REGIONS) {
            for (String dest : REGIONS) {
                if (origin.equals(dest)) continue;
                
                List<LogisticsCost> costs = logisticsCostRepository
                    .findByOriginRegionAndDestRegionAndCostDateBetween(
                        origin, dest, startDate, LocalDate.now()
                    );
                
                Map<String, Object> originBaseline = REGION_BASELINE.getOrDefault(
                    origin, new HashMap<>()
                );
                double baseCostPerKg = (Double) originBaseline.getOrDefault("logisticsCostPerKg", 0.8);
                
                BigDecimal historicalAvgCostPerKg = calculateHistoricalLogisticsCost(
                    origin, dest, startDate
                );
                
                costs.stream()
                    .filter(c -> !c.getIsCleaned())
                    .forEach(cost -> {
                        List<String> issues = new ArrayList<>();
                        
                        if (cost.getCostPerKg() == null) {
                            if (historicalAvgCostPerKg != null && 
                                historicalAvgCostPerKg.compareTo(BigDecimal.ZERO) > 0) {
                                cost.setCostPerKg(historicalAvgCostPerKg);
                                issues.add("Missing costPerKg, using historical average");
                            } else {
                                cost.setCostPerKg(BigDecimal.valueOf(baseCostPerKg));
                                issues.add("Missing costPerKg, using region baseline");
                            }
                        }
                        
                        if (cost.getCostPerCubic() == null) {
                            cost.setCostPerCubic(
                                cost.getCostPerKg().multiply(BigDecimal.valueOf(80))
                            );
                        }
                        
                        if (cost.getCostPerKg().compareTo(BigDecimal.valueOf(0.1)) < 0 ||
                            cost.getCostPerKg().compareTo(BigDecimal.valueOf(10.0)) > 0) {
                            issues.add("Abnormal costPerKg, corrected");
                            if (historicalAvgCostPerKg != null && 
                                historicalAvgCostPerKg.compareTo(BigDecimal.ZERO) > 0) {
                                cost.setCostPerKg(historicalAvgCostPerKg);
                            } else {
                                cost.setCostPerKg(BigDecimal.valueOf(baseCostPerKg));
                            }
                            cost.setCostPerCubic(
                                cost.getCostPerKg().multiply(BigDecimal.valueOf(80))
                            );
                        }
                        
                        if (cost.getEstimatedTimeHours() == null) {
                            cost.setEstimatedTimeHours(24);
                        } else if (cost.getEstimatedTimeHours() <= 0 ||
                                   cost.getEstimatedTimeHours() > 168) {
                            issues.add("Abnormal estimated time, set to 24h");
                            cost.setEstimatedTimeHours(24);
                        }
                        
                        if (cost.getFuelSurcharge() == null) {
                            cost.setFuelSurcharge(BigDecimal.valueOf(0.1));
                        }
                        
                        if (cost.getColdChainCost() == null) {
                            cost.setColdChainCost(BigDecimal.valueOf(0.3));
                        }
                        
                        if (cost.getTransportType() == null || 
                            cost.getTransportType().trim().isEmpty()) {
                            cost.setTransportType("公路");
                        }
                        
                        cost.setIsCleaned(true);
                        if (!issues.isEmpty()) {
                            log.info("Logistics cost cleaned for {}->{} on {}: {}", 
                                origin, dest, cost.getCostDate(), String.join("; ", issues));
                        }
                        logisticsCostRepository.save(cost);
                    });
            }
        }
    }
    
    private BigDecimal calculateMarketAveragePrice(Long vegetableId, LocalDate date) {
        List<MarketPrice> sameDayPrices = marketPriceRepository
            .findByVegetableIdAndPriceDateBetween(vegetableId, date, date);
        
        if (sameDayPrices.isEmpty()) {
            return BigDecimal.valueOf(5.0);
        }
        
        double avg = sameDayPrices.stream()
            .filter(p -> p.getAvgPrice() != null && 
                        p.getAvgPrice().compareTo(BigDecimal.ZERO) > 0)
            .mapToDouble(p -> p.getAvgPrice().doubleValue())
            .average()
            .orElse(5.0);
        
        return BigDecimal.valueOf(avg);
    }
    
    private BigDecimal calculateHistoricalAveragePrice(Long vegetableId, LocalDate date, int days) {
        LocalDate startDate = date.minusDays(days);
        LocalDate endDate = date.minusDays(1);
        
        List<MarketPrice> historicalPrices = marketPriceRepository
            .findByVegetableIdAndPriceDateBetween(vegetableId, startDate, endDate);
        
        if (historicalPrices.isEmpty()) {
            return null;
        }
        
        double avg = historicalPrices.stream()
            .filter(p -> p.getAvgPrice() != null && 
                        p.getAvgPrice().compareTo(BigDecimal.ZERO) > 0)
            .mapToDouble(p -> p.getAvgPrice().doubleValue())
            .average()
            .orElse(0.0);
        
        return avg > 0 ? BigDecimal.valueOf(avg) : null;
    }
    
    private BigDecimal calculateHistoricalLogisticsCost(String origin, String dest, LocalDate startDate) {
        LocalDate endDate = startDate.plusDays(6);
        
        List<LogisticsCost> historicalCosts = logisticsCostRepository
            .findByOriginRegionAndDestRegionAndCostDateBetween(origin, dest, startDate, endDate);
        
        if (historicalCosts.isEmpty()) {
            return null;
        }
        
        double avg = historicalCosts.stream()
            .filter(c -> c.getCostPerKg() != null && 
                        c.getCostPerKg().compareTo(BigDecimal.ZERO) > 0)
            .mapToDouble(c -> c.getCostPerKg().doubleValue())
            .average()
            .orElse(0.0);
        
        return avg > 0 ? BigDecimal.valueOf(avg) : null;
    }
    
    private MarketPrice generateMockMarketPrice(Long vegetableId, String market, LocalDate date) {
        MarketPrice price = new MarketPrice();
        price.setVegetableId(vegetableId);
        price.setMarket(market);
        price.setPriceDate(date);
        
        BigDecimal historicalAvg = calculateHistoricalAveragePrice(vegetableId, date, 14);
        BigDecimal basePrice;
        
        if (historicalAvg != null && historicalAvg.compareTo(BigDecimal.ZERO) > 0) {
            double variation = 0.95 + random.nextDouble() * 0.1;
            basePrice = historicalAvg.multiply(BigDecimal.valueOf(variation));
        } else {
            basePrice = BigDecimal.valueOf(2 + random.nextDouble() * 8);
        }
        
        BigDecimal dailyVariation = BigDecimal.valueOf((random.nextDouble() - 0.5) * 0.1);
        
        price.setOpeningPrice(basePrice);
        price.setClosingPrice(basePrice.multiply(BigDecimal.ONE.add(dailyVariation)));
        price.setHighestPrice(basePrice.multiply(BigDecimal.valueOf(1.03 + random.nextDouble() * 0.07)));
        price.setLowestPrice(basePrice.multiply(BigDecimal.valueOf(0.93 - random.nextDouble() * 0.07)));
        price.setAvgPrice(basePrice);
        price.setVolumeQuantity(1000 + random.nextDouble() * 5000);
        price.setUnit("公斤");
        price.setDataSource("模拟数据");
        price.setIsCleaned(false);
        
        return price;
    }
    
    private SalesData generateMockSalesData(Long vegetableId, LocalDateTime baseTime) {
        return generateUniformSalesData(
            vegetableId,
            baseTime.minusHours(random.nextInt(24)),
            BigDecimal.valueOf(10.0),
            BigDecimal.valueOf(5.0),
            1.0
        );
    }
    
    private WeatherData generateMockWeatherData(String region, LocalDate date) {
        WeatherData weather = new WeatherData();
        weather.setRegionCode(region);
        weather.setRegionName(region);
        weather.setWeatherDate(date);
        
        Map<String, Object> baseline = REGION_BASELINE.getOrDefault(region, new HashMap<>());
        int baseTemp = (Integer) baseline.getOrDefault("baseTemp", 20);
        int baseHumidity = (Integer) baseline.getOrDefault("baseHumidity", 50);
        
        Month month = date.getMonth();
        double seasonalFactor;
        if (month == Month.DECEMBER || month == Month.JANUARY || month == Month.FEBRUARY) {
            seasonalFactor = 0.7;
        } else if (month == Month.JUNE || month == Month.JULY || month == Month.AUGUST) {
            seasonalFactor = 1.3;
        } else {
            seasonalFactor = 1.0;
        }
        
        int adjustedBaseTemp = (int) (baseTemp * seasonalFactor);
        
        int tempVariation = random.nextInt(10) - 5;
        int avgTemp = adjustedBaseTemp + tempVariation;
        
        weather.setTempHigh(BigDecimal.valueOf(avgTemp + random.nextInt(8)));
        weather.setTempLow(BigDecimal.valueOf(avgTemp - random.nextInt(8)));
        weather.setTempAvg(BigDecimal.valueOf(avgTemp));
        
        List<String> conditionsByTemp = new ArrayList<>();
        if (avgTemp > 25) {
            conditionsByTemp.addAll(Arrays.asList("晴", "多云", "雷阵雨", "小雨"));
        } else if (avgTemp > 10) {
            conditionsByTemp.addAll(Arrays.asList("晴", "多云", "阴", "小雨", "中雨"));
        } else {
            conditionsByTemp.addAll(Arrays.asList("晴", "多云", "阴", "小雪"));
        }
        
        weather.setWeatherCondition(conditionsByTemp.get(random.nextInt(conditionsByTemp.size())));
        
        int humidityVariation = random.nextInt(20) - 10;
        weather.setHumidity(BigDecimal.valueOf(baseHumidity + humidityVariation));
        weather.setWindSpeed(BigDecimal.valueOf(random.nextDouble() * 10));
        weather.setPrecipitation(BigDecimal.valueOf(random.nextDouble() * 20));
        weather.setDataSource("模拟数据");
        weather.setIsCleaned(false);
        
        return weather;
    }
    
    private HolidayInfo generateMockHolidayInfo(LocalDate date) {
        HolidayInfo holiday = new HolidayInfo();
        holiday.setHolidayDate(date);
        holiday.setHolidayName("平日");
        holiday.setHolidayType("WORKDAY");
        
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        boolean isWeekend = dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
        
        holiday.setIsWeekend(isWeekend);
        holiday.setIsHoliday(false);
        holiday.setIsWorkday(!isWeekend);
        holiday.setIsPeakDay(isWeekend || random.nextDouble() < 0.1);
        holiday.setWeekNum(date.get(WeekFields.of(Locale.CHINA).weekOfWeekBasedYear()));
        holiday.setMonthNum(date.getMonthValue());
        holiday.setYearNum(date.getYear());
        holiday.setDayOfWeek(dayOfWeek.getValue());
        
        return holiday;
    }
    
    private LogisticsCost generateMockLogisticsCost(String origin, String dest, LocalDate date) {
        LogisticsCost cost = new LogisticsCost();
        cost.setOriginRegion(origin);
        cost.setDestRegion(dest);
        cost.setCostDate(date);
        
        Map<String, Object> originBaseline = REGION_BASELINE.getOrDefault(origin, new HashMap<>());
        double baseCostPerKg = (Double) originBaseline.getOrDefault("logisticsCostPerKg", 0.8);
        
        BigDecimal historicalAvg = calculateHistoricalLogisticsCost(origin, dest, date.minusDays(14));
        
        BigDecimal costPerKg;
        if (historicalAvg != null && historicalAvg.compareTo(BigDecimal.ZERO) > 0) {
            double variation = 0.95 + random.nextDouble() * 0.1;
            costPerKg = historicalAvg.multiply(BigDecimal.valueOf(variation));
        } else {
            int distanceFactor = calculateDistanceFactor(origin, dest);
            costPerKg = BigDecimal.valueOf(baseCostPerKg * distanceFactor);
        }
        
        cost.setCostPerKg(costPerKg.setScale(2, RoundingMode.HALF_UP));
        cost.setCostPerCubic(costPerKg.multiply(BigDecimal.valueOf(80)).setScale(2, RoundingMode.HALF_UP));
        
        int distanceFactor = calculateDistanceFactor(origin, dest);
        cost.setEstimatedTimeHours(12 + distanceFactor * 8 + random.nextInt(12));
        
        List<String> transportTypes = Arrays.asList("公路", "铁路", "航空");
        Map<String, Double> transportWeights = new HashMap<>();
        transportWeights.put("公路", 0.6);
        transportWeights.put("铁路", 0.3);
        transportWeights.put("航空", 0.1);
        
        String transportType = selectByWeight(transportWeights);
        cost.setTransportType(transportType);
        
        if ("航空".equals(transportType)) {
            cost.setCostPerKg(cost.getCostPerKg().multiply(BigDecimal.valueOf(2.5)));
            cost.setEstimatedTimeHours(Math.max(2, cost.getEstimatedTimeHours() / 4));
        } else if ("铁路".equals(transportType)) {
            cost.setCostPerKg(cost.getCostPerKg().multiply(BigDecimal.valueOf(0.7)));
        }
        
        cost.setFuelSurcharge(BigDecimal.valueOf(0.1 + random.nextDouble() * 0.3));
        cost.setColdChainCost(BigDecimal.valueOf(0.2 + random.nextDouble() * 0.6));
        cost.setDataSource("模拟数据");
        cost.setIsCleaned(false);
        
        return cost;
    }
    
    private int calculateDistanceFactor(String origin, String dest) {
        Map<String, Integer> regionIndex = new HashMap<>();
        regionIndex.put("东北", 0);
        regionIndex.put("华北", 1);
        regionIndex.put("华东", 2);
        regionIndex.put("华中", 3);
        regionIndex.put("华南", 4);
        regionIndex.put("西北", 5);
        regionIndex.put("西南", 6);
        
        int originIdx = regionIndex.getOrDefault(origin, 0);
        int destIdx = regionIndex.getOrDefault(dest, 0);
        
        int distance = Math.abs(originIdx - destIdx);
        return Math.max(1, distance);
    }
    
    public Map<String, Object> getCollectionStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("lastCollectionTime", LocalDateTime.now());
        status.put("marketPricesCount", marketPriceRepository.count());
        status.put("salesDataCount", salesDataRepository.count());
        status.put("weatherDataCount", weatherDataRepository.count());
        status.put("holidayInfoCount", holidayInfoRepository.count());
        status.put("logisticsCostCount", logisticsCostRepository.count());
        status.put("dailySalesRecordsPerVegetable", DAILY_SALES_RECORDS_PER_VEGETABLE);
        status.put("timeSlotDistribution", TIME_SLOT_WEIGHTS);
        return status;
    }
}
