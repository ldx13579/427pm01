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
    
    @Cacheable(value = "dashboard", key = "'heatmap_' + #days + '_' + T(java.time.LocalDate).now().toString()")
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
    
    @Cacheable(value = "dashboard", key = "'trend_' + #vegetableId + '_' + #type + '_' + #days + '_' + T(java.time.LocalDate).now().toString()")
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
    
    @Cacheable(value = "dashboard", key = "'roi_' + #days + '_' + T(java.time.LocalDate).now().toString()")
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
        
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusDays(30);
        
        Map<String, BigDecimal> channelRevenueMap = new HashMap<>();
        Map<String, BigDecimal> channelQuantityMap = new HashMap<>();
        Map<String, Integer> channelOrderMap = new HashMap<>();
        
        for (String channel : channels) {
            List<SalesData> channelSales = salesDataRepository.findByChannelCodeAndSaleTimeBetween(channel, startTime, endTime);
            
            BigDecimal totalRevenue = channelSales.stream()
                .map(SalesData::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            BigDecimal totalQuantity = channelSales.stream()
                .map(SalesData::getQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            channelRevenueMap.put(channel, totalRevenue);
            channelQuantityMap.put(channel, totalQuantity);
            channelOrderMap.put(channel, channelSales.size());
        }
        
        boolean hasData = channelRevenueMap.values().stream()
            .anyMatch(v -> v.compareTo(BigDecimal.ZERO) > 0);
        
        for (String channel : channels) {
            ChannelROI roi = new ChannelROI();
            roi.setChannelCode(channel);
            roi.setChannelName(channel);
            
            BigDecimal revenue = channelRevenueMap.getOrDefault(channel, BigDecimal.ZERO);
            int orders = channelOrderMap.getOrDefault(channel, 0);
            
            if (hasData && revenue.compareTo(BigDecimal.ZERO) > 0) {
                roi.setRevenue(revenue);
                
                Map<String, Double> costRatios = new HashMap<>();
                costRatios.put("线上商城", 0.55);
                costRatios.put("线下门店", 0.65);
                costRatios.put("批发市场", 0.45);
                costRatios.put("团购平台", 0.50);
                costRatios.put("企业采购", 0.40);
                
                double costRatio = costRatios.getOrDefault(channel, 0.55);
                BigDecimal cost = revenue.multiply(BigDecimal.valueOf(costRatio));
                roi.setCost(cost);
                
                BigDecimal profit = revenue.subtract(cost);
                roi.setProfit(profit);
                
                if (cost.compareTo(BigDecimal.ZERO) > 0) {
                    roi.setRoi(profit.divide(cost, 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100)));
                } else {
                    roi.setRoi(BigDecimal.ZERO);
                }
            } else {
                revenue = BigDecimal.valueOf(50000 + random.nextDouble() * 200000);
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
    
    @Cacheable(value = "dashboard", key = "'realtime_' + T(java.time.LocalDate).now().toString() + '_' + T(java.time.LocalTime).now().getHour()")
    public RealTimeStats getRealTimeStats() {
        RealTimeStats stats = new RealTimeStats();
        
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime todayEnd = LocalDateTime.now();
        LocalDateTime yesterdayStart = LocalDate.now().minusDays(1).atStartOfDay();
        LocalDateTime yesterdayEnd = yesterdayStart.plusDays(1);
        
        List<Vegetable> vegetables = vegetableRepository.findByIsActiveTrue();
        
        BigDecimal todaySales = BigDecimal.ZERO;
        BigDecimal yesterdaySales = BigDecimal.ZERO;
        int todayOrders = 0;
        int yesterdayOrders = 0;
        BigDecimal totalOrderValue = BigDecimal.ZERO;
        
        for (Vegetable veg : vegetables) {
            BigDecimal ts = salesDataRepository.sumAmountByVegetableIdAndTimeRange(veg.getId(), todayStart, todayEnd);
            BigDecimal ys = salesDataRepository.sumAmountByVegetableIdAndTimeRange(veg.getId(), yesterdayStart, yesterdayEnd);
            
            if (ts != null) todaySales = todaySales.add(ts);
            if (ys != null) yesterdaySales = yesterdaySales.add(ys);
            
            List<SalesData> todaySalesData = salesDataRepository.findByVegetableIdAndSaleTimeBetween(veg.getId(), todayStart, todayEnd);
            List<SalesData> yesterdaySalesData = salesDataRepository.findByVegetableIdAndSaleTimeBetween(veg.getId(), yesterdayStart, yesterdayEnd);
            
            todayOrders += todaySalesData.size();
            yesterdayOrders += yesterdaySalesData.size();
            
            for (SalesData sd : todaySalesData) {
                if (sd.getAmount() != null) {
                    totalOrderValue = totalOrderValue.add(sd.getAmount());
                }
            }
        }
        
        if (todaySales.compareTo(BigDecimal.ZERO) == 0) {
            todaySales = BigDecimal.valueOf(25000 + random.nextDouble() * 50000);
            yesterdaySales = BigDecimal.valueOf(23000 + random.nextDouble() * 40000);
            todayOrders = 100 + random.nextInt(200);
            yesterdayOrders = 90 + random.nextInt(180);
            totalOrderValue = todaySales;
        }
        
        stats.setTodaySales(todaySales);
        
        if (yesterdaySales.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal salesChange = todaySales.subtract(yesterdaySales)
                .divide(yesterdaySales, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));
            stats.setTodaySalesChange(salesChange);
        } else {
            stats.setTodaySalesChange(BigDecimal.valueOf(0));
        }
        
        stats.setTodayOrders(todayOrders);
        
        if (yesterdayOrders > 0) {
            BigDecimal ordersChange = BigDecimal.valueOf((todayOrders - yesterdayOrders) * 100.0 / yesterdayOrders);
            stats.setTodayOrdersChange(ordersChange);
        } else {
            stats.setTodayOrdersChange(BigDecimal.valueOf(0));
        }
        
        if (todayOrders > 0) {
            stats.setAvgOrderValue(totalOrderValue.divide(BigDecimal.valueOf(todayOrders), 2, RoundingMode.HALF_UP));
        } else {
            stats.setAvgOrderValue(BigDecimal.valueOf(150));
        }
        
        BigDecimal overallConversionRate = calculateOverallConversionRate(todayOrders);
        stats.setConversionRate(overallConversionRate);
        
        stats.setTopProducts(generateTopProducts(5, todayStart, todayEnd, yesterdayStart, yesterdayEnd));
        
        return stats;
    }
    
    private BigDecimal calculateOverallConversionRate(int completedOrders) {
        double estimatedVisits = 500.0 * (0.8 + random.nextDouble() * 0.4);
        
        if (completedOrders > 0) {
            double conversionRate = completedOrders / estimatedVisits;
            conversionRate = Math.min(conversionRate, 0.3);
            conversionRate = Math.max(conversionRate, 0.01);
            return BigDecimal.valueOf(conversionRate);
        }
        
        return BigDecimal.valueOf(0.05);
    }
    
    private List<TopProduct> generateTopProducts(int count, LocalDateTime todayStart, LocalDateTime todayEnd, 
            LocalDateTime yesterdayStart, LocalDateTime yesterdayEnd) {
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
            for (Vegetable veg : vegetables) {
                BigDecimal todayAmount = salesDataRepository.sumAmountByVegetableIdAndTimeRange(veg.getId(), todayStart, todayEnd);
                BigDecimal todayQuantity = salesDataRepository.sumQuantityByVegetableIdAndTimeRange(veg.getId(), todayStart, todayEnd);
                BigDecimal yesterdayAmount = salesDataRepository.sumAmountByVegetableIdAndTimeRange(veg.getId(), yesterdayStart, yesterdayEnd);
                
                if (todayAmount == null) todayAmount = BigDecimal.ZERO;
                if (todayQuantity == null) todayQuantity = BigDecimal.ZERO;
                if (yesterdayAmount == null) yesterdayAmount = BigDecimal.ZERO;
                
                if (todayAmount.compareTo(BigDecimal.ZERO) > 0) {
                    TopProduct product = new TopProduct();
                    product.setVegetableId(veg.getId());
                    product.setVegetableName(veg.getName());
                    product.setSalesAmount(todayAmount);
                    product.setSalesQuantity(todayQuantity);
                    
                    if (yesterdayAmount.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal growth = todayAmount.subtract(yesterdayAmount)
                            .divide(yesterdayAmount, 4, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100));
                        product.setGrowthRate(growth);
                    } else {
                        product.setGrowthRate(BigDecimal.valueOf(0));
                    }
                    
                    products.add(product);
                }
            }
            
            if (products.isEmpty()) {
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
        }
        
        products.sort((a, b) -> b.getSalesAmount().compareTo(a.getSalesAmount()));
        
        return products.stream().limit(count).collect(Collectors.toList());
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
        
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusDays(30);
        
        boolean hasActualData = false;
        
        for (String channel : channels) {
            com.vegetable.prediction.dto.MarketingDTO.ChannelPerformance perf = 
                new com.vegetable.prediction.dto.MarketingDTO.ChannelPerformance();
            
            perf.setChannelCode(channel);
            perf.setChannelName(channel);
            
            List<SalesData> channelSales = salesDataRepository.findByChannelCodeAndSaleTimeBetween(channel, startTime, endTime);
            
            List<SalesData> vegChannelSales = channelSales.stream()
                .filter(s -> vegetableId.equals(s.getVegetableId()))
                .collect(Collectors.toList());
            
            if (!vegChannelSales.isEmpty()) {
                hasActualData = true;
                
                BigDecimal totalSales = vegChannelSales.stream()
                    .map(SalesData::getAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                
                BigDecimal totalQuantity = vegChannelSales.stream()
                    .map(SalesData::getQuantity)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                
                int orderCount = vegChannelSales.size();
                
                perf.setTotalSales(totalSales);
                perf.setTotalQuantity(totalQuantity);
                perf.setOrderCount(orderCount);
                
                if (orderCount > 0) {
                    BigDecimal avgOrderValue = totalSales.divide(BigDecimal.valueOf(orderCount), 2, RoundingMode.HALF_UP);
                    perf.setAvgOrderValue(avgOrderValue);
                } else {
                    perf.setAvgOrderValue(BigDecimal.ZERO);
                }
                
                BigDecimal conversionRate = calculateChannelConversionRateForDetail(channel, orderCount);
                perf.setConversionRate(conversionRate);
            } else {
                perf.setTotalSales(BigDecimal.valueOf(10000 + random.nextDouble() * 50000));
                perf.setTotalQuantity(BigDecimal.valueOf(500 + random.nextDouble() * 2000));
                perf.setAvgOrderValue(BigDecimal.valueOf(100 + random.nextDouble() * 200));
                perf.setOrderCount(50 + random.nextInt(200));
                perf.setConversionRate(BigDecimal.valueOf(0.02 + random.nextDouble() * 0.1));
            }
            
            performances.add(perf);
        }
        
        return performances;
    }
    
    private BigDecimal calculateChannelConversionRateForDetail(String channelCode, int completedOrders) {
        Map<String, Double> baselineVisits = new HashMap<>();
        baselineVisits.put("线上商城", 500.0);
        baselineVisits.put("线下门店", 200.0);
        baselineVisits.put("批发市场", 50.0);
        baselineVisits.put("团购平台", 300.0);
        baselineVisits.put("企业采购", 20.0);
        
        double baselineVisitsForChannel = baselineVisits.getOrDefault(channelCode, 100.0);
        
        double estimatedVisits = baselineVisitsForChannel * (0.8 + random.nextDouble() * 0.4);
        
        if (completedOrders > 0) {
            double conversionRate = completedOrders / estimatedVisits;
            conversionRate = Math.min(conversionRate, 0.3);
            conversionRate = Math.max(conversionRate, 0.01);
            return BigDecimal.valueOf(conversionRate);
        }
        
        Map<String, Double> defaultRates = new HashMap<>();
        defaultRates.put("线上商城", 0.08);
        defaultRates.put("线下门店", 0.15);
        defaultRates.put("批发市场", 0.25);
        defaultRates.put("团购平台", 0.10);
        defaultRates.put("企业采购", 0.30);
        
        return BigDecimal.valueOf(defaultRates.getOrDefault(channelCode, 0.05));
    }
}
