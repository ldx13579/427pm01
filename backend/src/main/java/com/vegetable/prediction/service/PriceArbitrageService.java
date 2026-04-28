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
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PriceArbitrageService {
    
    private final PriceArbitrageAlertRepository priceArbitrageAlertRepository;
    private final MarketPriceRepository marketPriceRepository;
    private final VegetableRepository vegetableRepository;
    private final SalesDataRepository salesDataRepository;
    private final AppConfigProperties config;
    
    private static final int RECENT_ACTIVITY_DAYS = 7;
    
    @Scheduled(cron = "0 0 8 * * ?")
    @Transactional
    public void scheduledPriceArbitrageCheck() {
        log.info("Starting scheduled price arbitrage check...");
        
        if (!config.getArbitrage().getEnabled()) {
            log.info("Price arbitrage check is disabled in config.");
            return;
        }
        
        List<Long> activeVegetableIds = getRecentlyActiveVegetableIds();
        
        if (activeVegetableIds.isEmpty()) {
            log.info("No recently active vegetables found for price arbitrage check.");
            return;
        }
        
        log.info("Found {} recently active vegetables for price arbitrage check.", activeVegetableIds.size());
        
        BigDecimal thresholdPercent = BigDecimal.valueOf(config.getArbitrage().getDefaultThresholdPercent());
        
        for (Long vegetableId : activeVegetableIds) {
            try {
                checkPriceArbitrage(vegetableId, null, null, thresholdPercent);
            } catch (Exception e) {
                log.error("Price arbitrage check failed for vegetableId: {}", vegetableId, e);
            }
        }
        
        log.info("Scheduled price arbitrage check completed.");
    }
    
    private List<Long> getRecentlyActiveVegetableIds() {
        LocalDate today = LocalDate.now();
        LocalDate weekAgo = today.minusDays(RECENT_ACTIVITY_DAYS);
        
        Set<Long> activeIds = new LinkedHashSet<>();
        
        List<Long> salesActiveIds = salesDataRepository
            .findDistinctVegetableIdsBySaleTimeBetween(weekAgo.atStartOfDay(), today.atTime(23, 59, 59));
        activeIds.addAll(salesActiveIds);
        
        List<Long> priceActiveIds = marketPriceRepository
            .findDistinctVegetableIdsByPriceDateBetween(weekAgo, today);
        activeIds.addAll(priceActiveIds);
        
        log.debug("Found {} vegetables with recent sales, {} with recent price updates", 
            salesActiveIds.size(), priceActiveIds.size());
        
        return new ArrayList<>(activeIds);
    }
    
    @Transactional
    public List<PriceArbitrageAlertDTO> checkPriceArbitrage(Long vegetableId, 
            List<String> originMarkets, List<String> destMarkets, BigDecimal thresholdPercent) {
        
        Vegetable vegetable = vegetableRepository.findById(vegetableId)
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + vegetableId));
        
        List<String> useOriginMarkets = (originMarkets != null && !originMarkets.isEmpty()) 
            ? originMarkets : config.getArbitrage().getOriginMarkets();
        List<String> useDestMarkets = (destMarkets != null && !destMarkets.isEmpty()) 
            ? destMarkets : config.getArbitrage().getDestMarkets();
        BigDecimal useThreshold = (thresholdPercent != null) 
            ? thresholdPercent : BigDecimal.valueOf(config.getArbitrage().getDefaultThresholdPercent());
        
        LocalDate today = LocalDate.now();
        
        Map<String, BigDecimal> originPrices = getMarketPrices(vegetableId, useOriginMarkets, today);
        Map<String, BigDecimal> destPrices = getMarketPrices(vegetableId, useDestMarkets, today);
        
        List<PriceArbitrageAlertDTO> alerts = new ArrayList<>();
        
        for (Map.Entry<String, BigDecimal> originEntry : originPrices.entrySet()) {
            String originMarket = originEntry.getKey();
            BigDecimal originPrice = originEntry.getValue();
            
            if (originPrice == null || originPrice.compareTo(BigDecimal.ZERO) <= 0) continue;
            
            for (Map.Entry<String, BigDecimal> destEntry : destPrices.entrySet()) {
                String destMarket = destEntry.getKey();
                BigDecimal destPrice = destEntry.getValue();
                
                if (destPrice == null || destPrice.compareTo(BigDecimal.ZERO) <= 0) continue;
                
                BigDecimal priceSpread = destPrice.subtract(originPrice);
                BigDecimal spreadPercent = priceSpread.divide(originPrice, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
                
                if (spreadPercent.compareTo(useThreshold) > 0) {
                    PriceArbitrageAlert alert = createAlert(
                        vegetable, originMarket, destMarket, 
                        originPrice, destPrice, priceSpread, spreadPercent, useThreshold
                    );
                    alerts.add(convertToDTO(alert));
                }
            }
        }
        
        return alerts;
    }
    
    private Map<String, BigDecimal> getMarketPrices(Long vegetableId, List<String> markets, LocalDate date) {
        Map<String, BigDecimal> prices = new HashMap<>();
        
        for (String market : markets) {
            Optional<MarketPrice> marketPrice = marketPriceRepository
                .findByVegetableIdAndMarketAndPriceDate(vegetableId, market, date);
            
            if (marketPrice.isPresent() && marketPrice.get().getAvgPrice() != null) {
                prices.put(market, marketPrice.get().getAvgPrice());
            } else {
                Optional<MarketPrice> recentPrice = findRecentMarketPrice(vegetableId, market, date);
                recentPrice.ifPresent(mp -> {
                    if (mp.getAvgPrice() != null) {
                        prices.put(market, mp.getAvgPrice());
                    }
                });
            }
        }
        
        return prices;
    }
    
    private Optional<MarketPrice> findRecentMarketPrice(Long vegetableId, String market, LocalDate date) {
        List<MarketPrice> recentPrices = marketPriceRepository
            .findRecentPrices(vegetableId, date, 5);
        
        return recentPrices.stream()
            .filter(p -> market.equals(p.getMarket()))
            .findFirst();
    }
    
    private PriceArbitrageAlert createAlert(Vegetable vegetable, String originMarket, String destMarket,
            BigDecimal originPrice, BigDecimal destPrice, BigDecimal priceSpread, 
            BigDecimal spreadPercent, BigDecimal thresholdPercent) {
        
        PriceArbitrageAlert alert = new PriceArbitrageAlert();
        alert.setVegetableId(vegetable.getId());
        alert.setVegetableName(vegetable.getName());
        alert.setOriginMarket(originMarket);
        alert.setDestMarket(destMarket);
        alert.setOriginRegion(config.getArbitrage().getMarketRegionMap()
            .getOrDefault(originMarket, "未知"));
        alert.setDestRegion(config.getArbitrage().getMarketRegionMap()
            .getOrDefault(destMarket, "未知"));
        alert.setOriginPrice(originPrice);
        alert.setDestPrice(destPrice);
        alert.setPriceSpread(priceSpread);
        alert.setSpreadPercent(spreadPercent.setScale(2, RoundingMode.HALF_UP));
        alert.setThresholdPercent(thresholdPercent);
        alert.setAlertDate(LocalDate.now());
        
        if (spreadPercent.compareTo(BigDecimal.valueOf(20)) > 0) {
            alert.setAlertLevel("HIGH");
            alert.setRecommendedAction("强烈建议：暂停常规采购，启动产地直发促销，利差超过20%");
        } else if (spreadPercent.compareTo(BigDecimal.valueOf(15)) > 0) {
            alert.setAlertLevel("MEDIUM");
            alert.setRecommendedAction("建议：减少采购量，考虑产地直发，利差超过15%");
        } else {
            alert.setAlertLevel("LOW");
            alert.setRecommendedAction("关注：利差超过阈值，可考虑优化采购策略");
        }
        
        alert.setIsResolved(false);
        
        return priceArbitrageAlertRepository.save(alert);
    }
    
    @Cacheable(value = "priceArbitrage", key = "'alerts_' + #vegetableId + '_' + T(java.time.LocalDate).now().toString()")
    public List<PriceArbitrageAlertDTO> getAlertsByVegetable(Long vegetableId) {
        List<PriceArbitrageAlert> alerts = priceArbitrageAlertRepository
            .findUnresolvedByVegetableId(vegetableId);
        
        return alerts.stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }
    
    @Cacheable(value = "priceArbitrage", key = "'allAlerts_' + T(java.time.LocalDate).now().toString()")
    public List<PriceArbitrageAlertDTO> getAllActiveAlerts() {
        List<PriceArbitrageAlert> alerts = priceArbitrageAlertRepository.findByIsResolvedFalse();
        
        return alerts.stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }
    
    @Transactional
    public void resolveAlert(Long alertId, String notes) {
        PriceArbitrageAlert alert = priceArbitrageAlertRepository.findById(alertId)
            .orElseThrow(() -> new RuntimeException("Alert not found: " + alertId));
        
        alert.setIsResolved(true);
        alert.setResolvedAt(java.time.LocalDateTime.now());
        if (notes != null) {
            alert.setNotes(notes);
        }
        
        priceArbitrageAlertRepository.save(alert);
    }
    
    @Cacheable(value = "priceArbitrage", key = "'summary_' + #vegetableId + '_' + T(java.time.LocalDate).now().toString()")
    public PriceArbitrageSummary getSummary(Long vegetableId) {
        Vegetable vegetable = vegetableRepository.findById(vegetableId)
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + vegetableId));
        
        List<PriceArbitrageAlert> alerts = priceArbitrageAlertRepository
            .findUnresolvedByVegetableId(vegetableId);
        
        PriceArbitrageSummary summary = new PriceArbitrageSummary();
        summary.setVegetableId(vegetableId);
        summary.setVegetableName(vegetable.getName());
        
        if (!alerts.isEmpty()) {
            BigDecimal avgOriginPrice = alerts.stream()
                .map(PriceArbitrageAlert::getOriginPrice)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(alerts.size()), 2, RoundingMode.HALF_UP);
            
            BigDecimal avgDestPrice = alerts.stream()
                .map(PriceArbitrageAlert::getDestPrice)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(alerts.size()), 2, RoundingMode.HALF_UP);
            
            BigDecimal avgSpreadPercent = alerts.stream()
                .map(PriceArbitrageAlert::getSpreadPercent)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(alerts.size()), 2, RoundingMode.HALF_UP);
            
            summary.setAvgOriginPrice(avgOriginPrice);
            summary.setAvgDestPrice(avgDestPrice);
            summary.setAvgSpreadPercent(avgSpreadPercent);
            summary.setAlertCount(alerts.size());
            
            String highestLevel = alerts.stream()
                .map(PriceArbitrageAlert::getAlertLevel)
                .max(Comparator.comparing(l -> {
                    switch(l) {
                        case "HIGH": return 3;
                        case "MEDIUM": return 2;
                        default: return 1;
                    }
                }))
                .orElse("LOW");
            summary.setHighestAlertLevel(highestLevel);
            
            List<String> recommendations = alerts.stream()
                .map(PriceArbitrageAlert::getRecommendedAction)
                .distinct()
                .collect(Collectors.toList());
            summary.setRecommendedActions(recommendations);
        } else {
            summary.setAlertCount(0);
            summary.setAvgSpreadPercent(BigDecimal.ZERO);
        }
        
        return summary;
    }
    
    private PriceArbitrageAlertDTO convertToDTO(PriceArbitrageAlert alert) {
        PriceArbitrageAlertDTO dto = new PriceArbitrageAlertDTO();
        dto.setId(alert.getId());
        dto.setVegetableId(alert.getVegetableId());
        dto.setVegetableName(alert.getVegetableName());
        dto.setOriginRegion(alert.getOriginRegion());
        dto.setDestRegion(alert.getDestRegion());
        dto.setOriginMarket(alert.getOriginMarket());
        dto.setDestMarket(alert.getDestMarket());
        dto.setOriginPrice(alert.getOriginPrice());
        dto.setDestPrice(alert.getDestPrice());
        dto.setPriceSpread(alert.getPriceSpread());
        dto.setSpreadPercent(alert.getSpreadPercent());
        dto.setThresholdPercent(alert.getThresholdPercent());
        dto.setAlertDate(alert.getAlertDate());
        dto.setAlertLevel(alert.getAlertLevel());
        dto.setIsResolved(alert.getIsResolved());
        dto.setRecommendedAction(alert.getRecommendedAction());
        dto.setNotes(alert.getNotes());
        return dto;
    }
    
    public Map<String, Object> getMarketConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("originMarkets", this.config.getArbitrage().getOriginMarkets());
        config.put("destMarkets", this.config.getArbitrage().getDestMarkets());
        config.put("defaultThreshold", this.config.getArbitrage().getDefaultThresholdPercent());
        config.put("marketRegionMap", this.config.getArbitrage().getMarketRegionMap());
        config.put("enabled", this.config.getArbitrage().getEnabled());
        config.put("recentActivityDays", RECENT_ACTIVITY_DAYS);
        return config;
    }
}
