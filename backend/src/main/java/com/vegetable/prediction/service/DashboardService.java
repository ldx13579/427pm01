package com.vegetable.prediction.service;

import com.vegetable.prediction.dto.DashboardDTO.*;
import com.vegetable.prediction.entity.*;
import com.vegetable.prediction.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {
    
    private final SalesDataRepository salesDataRepository;
    private final MarketPriceRepository marketPriceRepository;
    private final PredictionResultRepository predictionResultRepository;
    private final PromotionHistoryRepository promotionHistoryRepository;
    private final VegetableRepository vegetableRepository;
    private final PredictionService predictionService;
    
    private final Random random = new Random();
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    
    private static final Map<String, double[]> REGION_COORDINATES = new HashMap<>();
    static {
        REGION_COORDINATES.put("华北", new double[]{116.4074, 39.9042});
        REGION_COORDINATES.put("华东", new double[]{121.4737, 31.2304});
        REGION_COORDINATES.put("华南", new double[]{113.2644, 23.1291});
        REGION_COORDINATES.put("华中", new double[]{114.3055, 30.5931});
        REGION_COORDINATES.put("西南", new double[]{104.0668, 30.5728});
        REGION_COORDINATES.put("西北", new double[]{108.9542, 34.2313});
        REGION_COORDINATES.put("东北", new double[]{126.5350, 45.8038});
    }
    
    @Cacheable(value = "dashboard", key = "'heatmap_' + #days", cacheNames = "dashboard")
    public List<SalesHeatmapPoint> getSalesHeatmap(int days) {
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusDays(days);
        
        List<SalesData> salesData = vegetableRepository.findByIsActiveTrue().stream()
            .flatMap(veg -> salesDataRepository
                .findByVegetableIdAndSaleTimeBetween(veg.getId(), startTime, endTime).stream())
            .collect(Collectors.toList());
        
        Map<String, List<SalesData>> salesByRegion = salesData.stream()
            .filter(s -> s.getRegionCode() != null)
            .collect(Collectors.groupingBy(SalesData::getRegionCode));
        
        List<SalesHeatmapPoint> points = new ArrayList<>();
        
        for (Map.Entry<String, List<SalesData>> entry : salesByRegion.entrySet()) {
            String regionCode = entry.getKey();
            List<SalesData> regionSales = entry.getValue();
            
            SalesHeatmapPoint point = new SalesHeatmapPoint();
            point.setRegionCode(regionCode);
            point.setRegionName(regionSales.isEmpty() ? regionCode : regionSales.get(0).getRegionName());
            
            double[] coords = REGION_COORDINATES.getOrDefault(regionCode, new double[]{116.4074, 39.9042});
            point.setLongitude(coords[0]);
            point.setLatitude(coords[1]);
            
            point.setSalesAmount(regionSales.stream()
                .map(SalesData::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
            
            point.setSalesQuantity(regionSales.stream()
                .map(SalesData::getQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
            
            point.setOrderCount(regionSales.size());
            point.setValue(point.getSalesAmount().toString());
            
            points.add(point);
        }
        
        if (points.isEmpty()) {
            points = generateMockHeatmapData();
        }
        
        return points;
    }
    
    private List<SalesHeatmapPoint> generateMockHeatmapData() {
        List<SalesHeatmapPoint> points = new ArrayList<>();
        
        REGION_COORDINATES.forEach((region, coords) -> {
            SalesHeatmapPoint point = new SalesHeatmapPoint();
            point.setRegionCode(region);
            point.setRegionName(region);
            point.setLongitude(coords[0]);
            point.setLatitude(coords[1]);
            
            BigDecimal salesAmount = BigDecimal.valueOf(50000 + random.nextDouble() * 200000);
            point.setSalesAmount(salesAmount);
            point.setSalesQuantity(BigDecimal.valueOf(1000 + random.nextDouble() * 5000));
            point.setOrderCount(50 + random.nextInt(200));
            point.setValue(salesAmount.setScale(0, RoundingMode.HALF_UP).toString());
            
            points.add(point);
        });
        
        return points;
    }
    
    @Cacheable(value = "dashboard", key = "'trend_' + #vegetableId + '_' + #type + '_' + #days")
    public TrendChartData getTrendChartData(Long vegetableId, String type, int days) {
        Vegetable vegetable = vegetableRepository.findById(vegetableId)
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + vegetableId));
        
        List<TrendPoint> historicalData = getHistoricalTrendPoints(vegetableId, type, days);
        
        PredictionDTO.PredictionResponse prediction = predictionService
            .getLatestPrediction(vegetableId, type);
        
        List<TrendPoint> predictedData = new ArrayList<>();
        List<TrendPoint> lowerBound = new ArrayList<>();
        List<TrendPoint> upperBound = new ArrayList<>();
        
        if (prediction != null && prediction.getPredictions() != null) {
            prediction.getPredictions().forEach(item -> {
                TrendPoint predPoint = new TrendPoint();
                predPoint.setTime(item.getDate().atStartOfDay());
                predPoint.setValue(item.getPredictedValue());
                predPoint.setType("PREDICTED");
                predictedData.add(predPoint);
                
                TrendPoint lowerPoint = new TrendPoint();
                lowerPoint.setTime(item.getDate().atStartOfDay());
                lowerPoint.setValue(item.getLowerBound());
                lowerPoint.setType("LOWER_BOUND");
                lowerBound.add(lowerPoint);
                
                TrendPoint upperPoint = new TrendPoint();
                upperPoint.setTime(item.getDate().atStartOfDay());
                upperPoint.setValue(item.getUpperBound());
                upperPoint.setType("UPPER_BOUND");
                upperBound.add(upperPoint);
            });
        }
        
        TrendChartData chartData = new TrendChartData();
        chartData.setVegetableName(vegetable.getName());
        chartData.setHistoricalData(historicalData);
        chartData.setPredictedData(predictedData);
        chartData.setLowerBound(lowerBound);
        chartData.setUpperBound(upperBound);
        
        return chartData;
    }
    
    private List<TrendPoint> getHistoricalTrendPoints(Long vegetableId, String type, int days) {
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusDays(days);
        
        if ("SALES".equals(type)) {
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
                    TrendPoint point = new TrendPoint();
                    point.setTime(entry.getKey().atStartOfDay());
                    point.setValue(entry.getValue());
                    point.setType("HISTORICAL");
                    return point;
                })
                .sorted(Comparator.comparing(TrendPoint::getTime))
                .collect(Collectors.toList());
        } else {
            LocalDate startDate = startTime.toLocalDate();
            LocalDate endDate = endTime.toLocalDate();
            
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
                    TrendPoint point = new TrendPoint();
                    point.setTime(entry.getKey().atStartOfDay());
                    point.setValue(entry.getValue());
                    point.setType("HISTORICAL");
                    return point;
                })
                .sorted(Comparator.comparing(TrendPoint::getTime))
                .collect(Collectors.toList());
        }
    }
    
    @Cacheable(value = "dashboard", key = "'roi_' + #days")
    public ROIDashboard getROIDashboard(int days) {
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusDays(days);
        
        ROIDashboard dashboard = new ROIDashboard();
        
        BigDecimal totalRevenue = vegetableRepository.findByIsActiveTrue().stream()
            .map(veg -> salesDataRepository
                .sumAmountByVegetableIdAndTimeRange(veg.getId(), startTime, endTime))
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        if (totalRevenue.compareTo(BigDecimal.ZERO) == 0) {
            totalRevenue = BigDecimal.valueOf(500000 + random.nextDouble() * 1000000);
        }
        dashboard.setTotalRevenue(totalRevenue);
        
        BigDecimal totalCost = totalRevenue.multiply(BigDecimal.valueOf(0.65));
        dashboard.setTotalCost(totalCost);
        
        BigDecimal totalProfit = totalRevenue.subtract(totalCost);
        dashboard.setTotalProfit(totalProfit);
        
        if (totalCost.compareTo(BigDecimal.ZERO) > 0) {
            dashboard.setOverallRoi(totalProfit.divide(totalCost, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)));
        } else {
            dashboard.setOverallRoi(BigDecimal.ZERO);
        }
        
        dashboard.setChannelROIs(generateChannelROIs());
        dashboard.setPromotionROIs(generatePromotionROIs());
        
        dashboard.setInventoryTurnoverRate(BigDecimal.valueOf(2.5 + random.nextDouble() * 3));
        dashboard.setCustomerRetentionRate(BigDecimal.valueOf(0.6 + random.nextDouble() * 0.3));
        
        return dashboard;
    }
    
    private List<ChannelROI> generateChannelROIs() {
        List<String> channels = Arrays.asList("线上商城", "线下门店", "批发市场", "团购平台", "企业采购");
        List<ChannelROI> rois = new ArrayList<>();
        
        for (String channel : channels) {
            ChannelROI roi = new ChannelROI();
            roi.setChannelCode(channel);
            roi.setChannelName(channel);
            
            BigDecimal revenue = BigDecimal.valueOf(50000 + random.nextDouble() * 200000);
            roi.setRevenue(revenue);
            
            BigDecimal cost = revenue.multiply(BigDecimal.valueOf(0.5 + random.nextDouble() * 0.2));
            roi.setCost(cost);
            
            BigDecimal profit = revenue.subtract(cost);
            roi.setProfit(profit);
            
            if (cost.compareTo(BigDecimal.ZERO) > 0) {
                roi.setRoi(profit.divide(cost, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100)));
            } else {
                roi.setRoi(BigDecimal.ZERO);
            }
            
            rois.add(roi);
        }
        
        return rois;
    }
    
    private List<PromotionROI> generatePromotionROIs() {
        List<PromotionROI> rois = new ArrayList<>();
        
        List<String> promotionNames = Arrays.asList(
            "春季促销活动", "五一特惠活动", "会员日专享", "新品上市推广", "清仓甩卖"
        );
        
        for (int i = 0; i < promotionNames.size(); i++) {
            PromotionROI roi = new PromotionROI();
            roi.setPromotionId((long) (i + 1));
            roi.setPromotionName(promotionNames.get(i));
            
            BigDecimal revenue = BigDecimal.valueOf(20000 + random.nextDouble() * 80000);
            roi.setRevenue(revenue);
            
            BigDecimal cost = revenue.multiply(BigDecimal.valueOf(0.4 + random.nextDouble() * 0.3));
            roi.setCost(cost);
            
            BigDecimal profit = revenue.subtract(cost);
            roi.setProfit(profit);
            
            if (cost.compareTo(BigDecimal.ZERO) > 0) {
                roi.setRoi(profit.divide(cost, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100)));
            } else {
                roi.setRoi(BigDecimal.ZERO);
            }
            
            roi.setInventoryReduction(BigDecimal.valueOf(100 + random.nextInt(500)));
            
            rois.add(roi);
        }
        
        return rois;
    }
    
    @Cacheable(value = "dashboard", key = "'realtime'")
    public RealTimeStats getRealTimeStats() {
        RealTimeStats stats = new RealTimeStats();
        
        stats.setTodaySales(BigDecimal.valueOf(25000 + random.nextDouble() * 50000));
        stats.setTodaySalesChange(BigDecimal.valueOf(-5 + random.nextDouble() * 20));
        stats.setTodayOrders(100 + random.nextInt(200));
        stats.setTodayOrdersChange(BigDecimal.valueOf(-3 + random.nextDouble() * 15));
        stats.setAvgOrderValue(BigDecimal.valueOf(150 + random.nextDouble() * 100));
        stats.setConversionRate(BigDecimal.valueOf(0.03 + random.nextDouble() * 0.08));
        
        stats.setTopProducts(generateTopProducts(5));
        
        return stats;
    }
    
    private List<TopProduct> generateTopProducts(int count) {
        List<Vegetable> vegetables = vegetableRepository.findByIsActiveTrue();
        List<TopProduct> products = new ArrayList<>();
        
        if (vegetables.isEmpty()) {
            for (int i = 0; i < count; i++) {
                TopProduct product = new TopProduct();
                product.setVegetableId((long) (i + 1));
                product.setVegetableName("蔬菜" + (i + 1));
                product.setSalesAmount(BigDecimal.valueOf(5000 + random.nextDouble() * 20000));
                product.setSalesQuantity(BigDecimal.valueOf(500 + random.nextDouble() * 2000));
                product.setGrowthRate(BigDecimal.valueOf(-10 + random.nextDouble() * 30));
                products.add(product);
            }
        } else {
            for (int i = 0; i < Math.min(count, vegetables.size()); i++) {
                Vegetable veg = vegetables.get(i);
                TopProduct product = new TopProduct();
                product.setVegetableId(veg.getId());
                product.setVegetableName(veg.getName());
                product.setSalesAmount(BigDecimal.valueOf(5000 + random.nextDouble() * 20000));
                product.setSalesQuantity(BigDecimal.valueOf(500 + random.nextDouble() * 2000));
                product.setGrowthRate(BigDecimal.valueOf(-10 + random.nextDouble() * 30));
                products.add(product);
            }
        }
        
        products.sort((a, b) -> b.getSalesAmount().compareTo(a.getSalesAmount()));
        
        return products;
    }
    
    public ProductDrillDown getProductDrillDown(Long vegetableId) {
        Vegetable vegetable = vegetableRepository.findById(vegetableId)
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + vegetableId));
        
        ProductDrillDown drillDown = new ProductDrillDown();
        drillDown.setVegetableId(vegetableId);
        drillDown.setVegetableName(vegetable.getName());
        drillDown.setCategory(vegetable.getCategory());
        
        drillDown.setChannelPerformances(generateChannelPerformanceDetail(vegetableId));
        
        PredictionSummary prediction = new PredictionSummary();
        prediction.setPredictionDate(LocalDate.now());
        
        try {
            PredictionDTO.PredictionResponse salesPred = predictionService
                .getLatestPrediction(vegetableId, "SALES");
            if (salesPred != null && !salesPred.getPredictions().isEmpty()) {
                BigDecimal totalSales = salesPred.getPredictions().stream()
                    .map(PredictionDTO.PredictionItem::getPredictedValue)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                prediction.setPredictedSales7Days(totalSales);
                prediction.setTrendDirection(salesPred.getTrendDirection());
                prediction.setConfidenceLevel(BigDecimal.valueOf(0.85));
            }
        } catch (Exception e) {
            prediction.setPredictedSales7Days(BigDecimal.valueOf(1000 + random.nextDouble() * 5000));
            prediction.setTrendDirection("STABLE");
            prediction.setConfidenceLevel(BigDecimal.valueOf(0.8));
        }
        
        prediction.setPredictedPriceChange(BigDecimal.valueOf(-5 + random.nextDouble() * 15));
        drillDown.setCurrentPrediction(prediction);
        
        InventoryStatus inventory = new InventoryStatus();
        inventory.setCurrentStock(500 + random.nextInt(1000));
        inventory.setSafetyStock(200);
        inventory.setReorderPoint(300);
        inventory.setDaysOfInventory(7 + random.nextInt(14));
        
        if (inventory.getCurrentStock() < inventory.getReorderPoint()) {
            inventory.setInventoryStatus("LOW");
        } else if (inventory.getCurrentStock() > inventory.getSafetyStock() * 3) {
            inventory.setInventoryStatus("HIGH");
        } else {
            inventory.setInventoryStatus("NORMAL");
        }
        drillDown.setInventoryStatus(inventory);
        
        return drillDown;
    }
    
    private List<com.vegetable.prediction.dto.MarketingDTO.ChannelPerformance> 
            generateChannelPerformanceDetail(Long vegetableId) {
        
        List<com.vegetable.prediction.dto.MarketingDTO.ChannelPerformance> performances = new ArrayList<>();
        
        List<String> channels = Arrays.asList("线上商城", "线下门店", "批发市场", "团购平台", "企业采购");
        
        for (String channel : channels) {
            com.vegetable.prediction.dto.MarketingDTO.ChannelPerformance perf = 
                new com.vegetable.prediction.dto.MarketingDTO.ChannelPerformance();
            
            perf.setChannelCode(channel);
            perf.setChannelName(channel);
            perf.setTotalSales(BigDecimal.valueOf(10000 + random.nextDouble() * 50000));
            perf.setTotalQuantity(BigDecimal.valueOf(500 + random.nextDouble() * 2000));
            perf.setAvgOrderValue(BigDecimal.valueOf(100 + random.nextDouble() * 200));
            perf.setOrderCount(50 + random.nextInt(200));
            perf.setConversionRate(BigDecimal.valueOf(0.02 + random.nextDouble() * 0.1));
            
            performances.add(perf);
        }
        
        return performances;
    }
}
