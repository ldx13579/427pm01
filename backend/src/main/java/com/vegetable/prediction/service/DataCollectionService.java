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
    
    @Scheduled(cron = "${app.data-collection.schedule:0 0 6 * * ?")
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
        LocalDateTime now = LocalDateTime.now();
        
        vegetableRepository.findByIsActiveTrue().forEach(veg -> {
            int salesCount = random.nextInt(20) + 5;
            for (int i = 0; i < salesCount; i++) {
                SalesData sales = generateMockSalesData(veg.getId(), now);
                salesDataRepository.save(sales);
            }
        });
        log.info("Sales data collection completed.");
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
                    issues.add("Missing price data, using market average");
                    price.setAvgPrice(BigDecimal.valueOf(5.0));
                }
            }
            
            if (price.getHighestPrice() == null) {
                price.setHighestPrice(price.getAvgPrice().multiply(BigDecimal.valueOf(1.1)));
            }
            if (price.getLowestPrice() == null) {
                price.setLowestPrice(price.getAvgPrice().multiply(BigDecimal.valueOf(0.9)));
            }
            
            if (price.getAvgPrice().compareTo(BigDecimal.ZERO) <= 0 || 
                price.getAvgPrice().compareTo(BigDecimal.valueOf(100)) > 0) {
                issues.add("Abnormal price value, corrected");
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
    }
    
    private void cleanLogisticsCost() {
    }
    
    private MarketPrice generateMockMarketPrice(Long vegetableId, String market, LocalDate date) {
        MarketPrice price = new MarketPrice();
        price.setVegetableId(vegetableId);
        price.setMarket(market);
        price.setPriceDate(date);
        
        BigDecimal basePrice = BigDecimal.valueOf(2 + random.nextDouble() * 8);
        BigDecimal variation = BigDecimal.valueOf((random.nextDouble() - 0.5) * 0.2;
        
        price.setOpeningPrice(basePrice);
        price.setClosingPrice(basePrice.multiply(BigDecimal.ONE.add(variation)));
        price.setHighestPrice(basePrice.multiply(BigDecimal.valueOf(1.05 + random.nextDouble() * 0.1)));
        price.setLowestPrice(basePrice.multiply(BigDecimal.valueOf(0.85 + random.nextDouble() * 0.1)));
        price.setAvgPrice(basePrice);
        price.setVolumeQuantity(1000 + random.nextDouble() * 5000);
        price.setUnit("公斤");
        price.setDataSource("模拟数据");
        price.setIsCleaned(false);
        
        return price;
    }
    
    private SalesData generateMockSalesData(Long vegetableId, LocalDateTime baseTime) {
        SalesData sales = new SalesData();
        sales.setVegetableId(vegetableId);
        sales.setSaleTime(baseTime.minusHours(random.nextInt(24)));
        
        BigDecimal quantity = BigDecimal.valueOf(random.nextDouble() * 50 + 1);
        BigDecimal unitPrice = BigDecimal.valueOf(2 + random.nextDouble() * 10);
        
        sales.setQuantity(quantity);
        sales.setUnitPrice(unitPrice);
        sales.setAmount(quantity.multiply(unitPrice));
        sales.setUnit("公斤");
        
        String channel = CHANNELS.get(random.nextInt(CHANNELS.size()));
        sales.setChannelCode(channel);
        sales.setChannelName(channel);
        
        String region = REGIONS.get(random.nextInt(REGIONS.size()));
        sales.setRegionCode(region);
        sales.setRegionName(region);
        
        sales.setIsPromotion(random.nextDouble() < 0.15);
        sales.setDataSource("模拟数据");
        
        return sales;
    }
    
    private WeatherData generateMockWeatherData(String region, LocalDate date) {
        WeatherData weather = new WeatherData();
        weather.setRegionCode(region);
        weather.setRegionName(region);
        weather.setWeatherDate(date);
        
        int baseTemp = 15 + random.nextInt(20);
        weather.setTempHigh(BigDecimal.valueOf(baseTemp + random.nextInt(10)));
        weather.setTempLow(BigDecimal.valueOf(baseTemp - random.nextInt(10)));
        weather.setTempAvg(BigDecimal.valueOf(baseTemp));
        weather.setWeatherCondition(WEATHER_CONDITIONS.get(random.nextInt(WEATHER_CONDITIONS.size())));
        weather.setHumidity(BigDecimal.valueOf(30 + random.nextDouble() * 50));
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
        
        List<String> transportTypes = Arrays.asList("公路", "铁路", "航空");
        cost.setTransportType(transportTypes.get(random.nextInt(transportTypes.size())));
        
        cost.setCostPerKg(BigDecimal.valueOf(0.5 + random.nextDouble() * 2));
        cost.setCostPerCubic(BigDecimal.valueOf(50 + random.nextDouble() * 100));
        cost.setEstimatedTimeHours(12 + random.nextInt(48));
        cost.setFuelSurcharge(BigDecimal.valueOf(random.nextDouble() * 0.5));
        cost.setColdChainCost(BigDecimal.valueOf(random.nextDouble() * 1));
        cost.setDataSource("模拟数据");
        cost.setIsCleaned(false);
        
        return cost;
    }
    
    public Map<String, Object> getCollectionStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("lastCollectionTime", LocalDateTime.now());
        status.put("marketPricesCount", marketPriceRepository.count());
        status.put("salesDataCount", salesDataRepository.count());
        status.put("weatherDataCount", weatherDataRepository.count());
        status.put("holidayInfoCount", holidayInfoRepository.count());
        status.put("logisticsCostCount", logisticsCostRepository.count());
        return status;
    }
}
