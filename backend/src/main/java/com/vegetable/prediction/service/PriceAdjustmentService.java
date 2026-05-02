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
public class PriceAdjustmentService {
    
    private final PriceAdjustmentSuggestionRepository suggestionRepository;
    private final PriceArbitrageAlertRepository alertRepository;
    private final MarketPriceRepository marketPriceRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final VegetableRepository vegetableRepository;
    private final SalesDataRepository salesDataRepository;
    private final SystemConfigService systemConfigService;
    
    private static final BigDecimal RED_ALERT_THRESHOLD = BigDecimal.valueOf(20);
    private static final BigDecimal DEFAULT_DISCOUNT_BASE = BigDecimal.valueOf(5);
    private static final BigDecimal DAILY_SALES_ESTIMATE = BigDecimal.valueOf(20);
    
    @Scheduled(cron = "0 0 * * * ?")
    @Transactional
    public void scheduledPriceAdjustmentCheck() {
        log.info("Starting scheduled price adjustment check (every hour)...");
        
        if (!systemConfigService.isArbitrageEnabled()) {
            log.info("Price arbitrage check is disabled in config.");
            return;
        }
        
        LocalDate today = LocalDate.now();
        LocalDate thresholdDate = today.minusDays(3);
        
        List<PriceArbitrageAlert> highAlerts = alertRepository.findByAlertDateBetween(thresholdDate, today).stream()
            .filter(alert -> alert.getSpreadPercent() != null 
                && alert.getSpreadPercent().compareTo(RED_ALERT_THRESHOLD) >= 0)
            .filter(alert -> !alert.getIsResolved())
            .collect(Collectors.toList());
        
        log.info("Found {} high alerts (spread >= 20%) for price adjustment check", highAlerts.size());
        
        for (PriceArbitrageAlert alert : highAlerts) {
            try {
                generatePriceAdjustmentSuggestion(alert);
            } catch (Exception e) {
                log.error("Failed to generate price adjustment suggestion for alert: {}", alert.getId(), e);
            }
        }
        
        log.info("Scheduled price adjustment check completed.");
    }
    
    @Transactional
    public PriceAdjustmentSuggestion generatePriceAdjustmentSuggestion(PriceArbitrageAlert alert) {
        Long vegetableId = alert.getVegetableId();
        String vegetableName = alert.getVegetableName();
        BigDecimal spreadPercent = alert.getSpreadPercent();
        
        log.info("Generating price adjustment suggestion for {}: spreadPercent={}%", 
            vegetableName, spreadPercent);
        
        BigDecimal currentStock = inventoryLotRepository.sumCurrentQuantityByVegetableId(vegetableId);
        if (currentStock == null) currentStock = BigDecimal.ZERO;
        
        BigDecimal avgDailySales = calculateAverageDailySales(vegetableId);
        
        BigDecimal suggestedDiscount = calculateSuggestedDiscount(spreadPercent, currentStock);
        
        String promotionType = determinePromotionType(spreadPercent, currentStock, avgDailySales);
        
        Integer estimatedStopLossDays = calculateEstimatedStopLossDays(
            currentStock, avgDailySales, suggestedDiscount);
        
        BigDecimal estimatedLoss = calculateEstimatedLoss(
            currentStock, suggestedDiscount, alert.getOriginPrice());
        
        BigDecimal suggestedSalesTarget = calculateSuggestedSalesTarget(
            currentStock, avgDailySales, estimatedStopLossDays);
        
        PriceAdjustmentSuggestion suggestion = new PriceAdjustmentSuggestion();
        suggestion.setVegetableId(vegetableId);
        suggestion.setVegetableName(vegetableName);
        suggestion.setOriginMarket(alert.getOriginMarket());
        suggestion.setDestMarket(alert.getDestMarket());
        suggestion.setOriginPrice(alert.getOriginPrice());
        suggestion.setDestPrice(alert.getDestPrice());
        suggestion.setPriceSpread(alert.getPriceSpread());
        suggestion.setSpreadPercent(spreadPercent);
        suggestion.setSuggestedDiscountPercent(suggestedDiscount);
        suggestion.setSuggestedPromotionType(promotionType);
        suggestion.setEstimatedStopLossDays(estimatedStopLossDays);
        suggestion.setEstimatedLossAmount(estimatedLoss);
        suggestion.setCurrentStockQuantity(currentStock);
        suggestion.setSuggestedSalesTarget(suggestedSalesTarget);
        suggestion.setSuggestionDate(LocalDate.now());
        suggestion.setStatus("PENDING");
        suggestion.setIsImplemented(false);
        
        suggestion.setActionNotes(generateActionNotes(
            vegetableName, spreadPercent, suggestedDiscount, 
            promotionType, estimatedStopLossDays, currentStock));
        
        return suggestionRepository.save(suggestion);
    }
    
    private BigDecimal calculateAverageDailySales(Long vegetableId) {
        try {
            LocalDateTime endTime = LocalDate.now().atStartOfDay();
            LocalDateTime startTime = endTime.minusDays(30);
            
            List<SalesData> salesData = salesDataRepository
                .findByVegetableIdAndSaleTimeBetween(vegetableId, startTime, endTime);
            
            if (salesData.isEmpty()) {
                return DAILY_SALES_ESTIMATE;
            }
            
            BigDecimal totalQuantity = salesData.stream()
                .map(SalesData::getQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            Map<LocalDate, List<SalesData>> salesByDate = salesData.stream()
                .collect(Collectors.groupingBy(s -> s.getSaleTime().toLocalDate()));
            
            int daysWithSales = salesByDate.size();
            if (daysWithSales == 0) return DAILY_SALES_ESTIMATE;
            
            return totalQuantity.divide(BigDecimal.valueOf(daysWithSales), 2, RoundingMode.HALF_UP);
            
        } catch (Exception e) {
            log.warn("Failed to calculate average daily sales: {}", e.getMessage());
            return DAILY_SALES_ESTIMATE;
        }
    }
    
    private BigDecimal calculateSuggestedDiscount(BigDecimal spreadPercent, BigDecimal currentStock) {
        if (spreadPercent == null) return DEFAULT_DISCOUNT_BASE;
        
        BigDecimal baseDiscount = DEFAULT_DISCOUNT_BASE;
        
        if (spreadPercent.compareTo(BigDecimal.valueOf(30)) >= 0) {
            baseDiscount = BigDecimal.valueOf(20);
        } else if (spreadPercent.compareTo(BigDecimal.valueOf(25)) >= 0) {
            baseDiscount = BigDecimal.valueOf(15);
        } else if (spreadPercent.compareTo(BigDecimal.valueOf(20)) >= 0) {
            baseDiscount = BigDecimal.valueOf(10);
        }
        
        if (currentStock.compareTo(BigDecimal.valueOf(100)) > 0) {
            baseDiscount = baseDiscount.add(BigDecimal.valueOf(5));
        }
        
        return baseDiscount.min(BigDecimal.valueOf(50));
    }
    
    private String determinePromotionType(BigDecimal spreadPercent, BigDecimal stock, BigDecimal dailySales) {
        if (spreadPercent == null) return "普通促销";
        
        BigDecimal salesRatio = dailySales.compareTo(BigDecimal.ZERO) > 0 
            ? stock.divide(dailySales, 2, RoundingMode.HALF_UP)
            : BigDecimal.valueOf(10);
        
        if (spreadPercent.compareTo(BigDecimal.valueOf(30)) >= 0 && salesRatio.compareTo(BigDecimal.valueOf(5)) > 0) {
            return "买一送一";
        } else if (spreadPercent.compareTo(BigDecimal.valueOf(25)) >= 0 && salesRatio.compareTo(BigDecimal.valueOf(3)) > 0) {
            return "限时特惠";
        } else if (spreadPercent.compareTo(BigDecimal.valueOf(20)) >= 0) {
            return "折扣促销";
        } else if (salesRatio.compareTo(BigDecimal.valueOf(7)) > 0) {
            return "组合套餐";
        }
        
        return "会员专享";
    }
    
    private Integer calculateEstimatedStopLossDays(
            BigDecimal stock, BigDecimal dailySales, BigDecimal discount) {
        
        if (dailySales == null || dailySales.compareTo(BigDecimal.ZERO) <= 0) {
            dailySales = DAILY_SALES_ESTIMATE;
        }
        
        BigDecimal discountFactor = BigDecimal.ONE.add(
            discount.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        
        BigDecimal effectiveDailySales = dailySales.multiply(discountFactor);
        
        if (effectiveDailySales.compareTo(BigDecimal.ZERO) <= 0) {
            return 7;
        }
        
        BigDecimal days = stock.divide(effectiveDailySales, 2, RoundingMode.HALF_UP);
        
        return Math.max(1, Math.min(14, days.intValue()));
    }
    
    private BigDecimal calculateEstimatedLoss(
            BigDecimal stock, BigDecimal discount, BigDecimal purchasePrice) {
        
        if (purchasePrice == null || purchasePrice.compareTo(BigDecimal.ZERO) <= 0) {
            purchasePrice = BigDecimal.valueOf(5);
        }
        
        BigDecimal discountFactor = discount.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        
        BigDecimal estimatedLoss = stock.multiply(purchasePrice).multiply(discountFactor);
        
        return estimatedLoss.setScale(2, RoundingMode.HALF_UP);
    }
    
    private BigDecimal calculateSuggestedSalesTarget(
            BigDecimal stock, BigDecimal dailySales, Integer stopLossDays) {
        
        if (stopLossDays == null || stopLossDays <= 0) {
            stopLossDays = 3;
        }
        
        if (dailySales == null || dailySales.compareTo(BigDecimal.ZERO) <= 0) {
            dailySales = DAILY_SALES_ESTIMATE;
        }
        
        BigDecimal target = stock.divide(BigDecimal.valueOf(stopLossDays), 2, RoundingMode.HALF_UP);
        
        return target.max(dailySales.multiply(BigDecimal.valueOf(1.5)));
    }
    
    private String generateActionNotes(String vegetableName, BigDecimal spreadPercent, 
            BigDecimal discount, String promotionType, Integer stopLossDays, BigDecimal stock) {
        
        return String.format(
            "【价格倒挂预警处理建议】%s当前产地与销地差价达到%.1f%%，建议立即启动促销策略。" +
            "建议促销力度：%s（折扣%.0f%%），预估止损天数：%d天。" +
            "当前库存：%.0f公斤，请优先安排该蔬菜的销售计划，" +
            "考虑减少常规采购量或启动产地直发促销以降低损失风险。",
            vegetableName, spreadPercent, promotionType, discount, stopLossDays, stock);
    }
    
    @Cacheable(value = "priceAdjustment", key = "'dashboardAlerts_' + T(java.time.LocalDate).now().toString()")
    public List<Map<String, Object>> getDashboardRedAlerts() {
        LocalDate today = LocalDate.now();
        LocalDate thresholdDate = today.minusDays(1);
        
        List<PriceArbitrageAlert> highAlerts = alertRepository.findByAlertDateBetween(thresholdDate, today).stream()
            .filter(alert -> alert.getSpreadPercent() != null 
                && alert.getSpreadPercent().compareTo(RED_ALERT_THRESHOLD) >= 0)
            .filter(alert -> !alert.getIsResolved())
            .sorted(Comparator.comparing(PriceArbitrageAlert::getSpreadPercent, Comparator.reverseOrder()))
            .collect(Collectors.toList());
        
        List<Map<String, Object>> result = new ArrayList<>();
        
        for (PriceArbitrageAlert alert : highAlerts) {
            Map<String, Object> alertMap = new LinkedHashMap<>();
            alertMap.put("id", alert.getId());
            alertMap.put("vegetableId", alert.getVegetableId());
            alertMap.put("vegetableName", alert.getVegetableName());
            alertMap.put("originMarket", alert.getOriginMarket());
            alertMap.put("destMarket", alert.getDestMarket());
            alertMap.put("spreadPercent", alert.getSpreadPercent());
            alertMap.put("alertLevel", "RED");
            alertMap.put("alertDate", alert.getAlertDate());
            alertMap.put("recommendedAction", alert.getRecommendedAction());
            alertMap.put("isResolved", alert.getIsResolved());
            
            List<PriceAdjustmentSuggestion> suggestions = suggestionRepository
                .findByVegetableIdOrderByCreatedAtDesc(alert.getVegetableId()).stream()
                .filter(s -> s.getSuggestionDate() != null 
                    && !s.getSuggestionDate().isBefore(thresholdDate))
                .limit(3)
                .collect(Collectors.toList());
            
            if (!suggestions.isEmpty()) {
                PriceAdjustmentSuggestion suggestion = suggestions.get(0);
                alertMap.put("suggestedDiscount", suggestion.getSuggestedDiscountPercent());
                alertMap.put("promotionType", suggestion.getSuggestedPromotionType());
                alertMap.put("stopLossDays", suggestion.getEstimatedStopLossDays());
                alertMap.put("estimatedLoss", suggestion.getEstimatedLossAmount());
                alertMap.put("currentStock", suggestion.getCurrentStockQuantity());
                alertMap.put("suggestionId", suggestion.getId());
                alertMap.put("hasSuggestion", true);
            } else {
                alertMap.put("hasSuggestion", false);
            }
            
            result.add(alertMap);
        }
        
        log.debug("Found {} red alerts for dashboard", result.size());
        return result;
    }
    
    @Cacheable(value = "priceAdjustment", key = "'pendingSuggestions'")
    public List<PriceAdjustmentSuggestion> getPendingSuggestions() {
        return suggestionRepository.findByIsImplementedFalse();
    }
    
    @Cacheable(value = "priceAdjustment", key = "'recentSuggestions_' + #days")
    public List<PriceAdjustmentSuggestion> getRecentSuggestions(int days) {
        LocalDate thresholdDate = LocalDate.now().minusDays(days);
        return suggestionRepository.findRecentSuggestions(thresholdDate);
    }
    
    @Transactional
    @CacheEvict(value = "priceAdjustment", allEntries = true)
    public void implementSuggestion(Long suggestionId, String implementedBy, String resultNotes) {
        PriceAdjustmentSuggestion suggestion = suggestionRepository.findById(suggestionId)
            .orElseThrow(() -> new RuntimeException("Suggestion not found: " + suggestionId));
        
        suggestion.setIsImplemented(true);
        suggestion.setImplementedAt(LocalDateTime.now());
        suggestion.setImplementedBy(implementedBy);
        suggestion.setResultNotes(resultNotes);
        suggestion.setStatus("IMPLEMENTED");
        
        suggestionRepository.save(suggestion);
        
        log.info("Price adjustment suggestion implemented: id={}, by={}", suggestionId, implementedBy);
    }
    
    @Transactional
    @CacheEvict(value = "priceAdjustment", allEntries = true)
    public PriceAdjustmentSuggestion createManualSuggestion(Long vegetableId, 
            BigDecimal suggestedDiscount, String promotionType, String notes) {
        
        Vegetable vegetable = vegetableRepository.findById(vegetableId)
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + vegetableId));
        
        BigDecimal currentStock = inventoryLotRepository.sumCurrentQuantityByVegetableId(vegetableId);
        if (currentStock == null) currentStock = BigDecimal.ZERO;
        
        BigDecimal avgDailySales = calculateAverageDailySales(vegetableId);
        Integer stopLossDays = calculateEstimatedStopLossDays(currentStock, avgDailySales, suggestedDiscount);
        
        PriceAdjustmentSuggestion suggestion = new PriceAdjustmentSuggestion();
        suggestion.setVegetableId(vegetableId);
        suggestion.setVegetableName(vegetable.getName());
        suggestion.setSuggestedDiscountPercent(suggestedDiscount);
        suggestion.setSuggestedPromotionType(promotionType);
        suggestion.setEstimatedStopLossDays(stopLossDays);
        suggestion.setCurrentStockQuantity(currentStock);
        suggestion.setSuggestionDate(LocalDate.now());
        suggestion.setStatus("MANUAL");
        suggestion.setIsImplemented(false);
        suggestion.setActionNotes(notes);
        
        return suggestionRepository.save(suggestion);
    }
    
    public Map<String, Object> getPriceAdjustmentSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        
        long pendingCount = suggestionRepository.countPendingSuggestions();
        long mustClearCount = inventoryLotRepository.countMustClearTonight();
        
        LocalDate today = LocalDate.now();
        LocalDate thresholdDate = today.minusDays(1);
        
        long redAlertCount = alertRepository.findByAlertDateBetween(thresholdDate, today).stream()
            .filter(alert -> alert.getSpreadPercent() != null 
                && alert.getSpreadPercent().compareTo(RED_ALERT_THRESHOLD) >= 0)
            .filter(alert -> !alert.getIsResolved())
            .count();
        
        summary.put("pendingSuggestionsCount", pendingCount);
        summary.put("mustClearTonightCount", mustClearCount);
        summary.put("redAlertCount", redAlertCount);
        summary.put("redAlertThreshold", RED_ALERT_THRESHOLD);
        summary.put("lastCheckTime", LocalDateTime.now());
        
        if (redAlertCount > 0) {
            summary.put("hasRedAlerts", true);
            summary.put("alertMessage", String.format("有%d个蔬菜品种价格倒挂超过20%%，请立即处理！", redAlertCount));
        } else {
            summary.put("hasRedAlerts", false);
            summary.put("alertMessage", "暂无价格倒挂超过20%的预警");
        }
        
        return summary;
    }
}
