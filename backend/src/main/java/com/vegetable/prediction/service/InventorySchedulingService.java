package com.vegetable.prediction.service;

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
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventorySchedulingService {
    
    private final InventoryLotRepository inventoryLotRepository;
    private final VegetableRepository vegetableRepository;
    private final PredictionService predictionService;
    private final SalesDataRepository salesDataRepository;
    
    private static final int URGENCY_THRESHOLD_DAYS = 3;
    private static final int WARNING_THRESHOLD_DAYS = 7;
    
    @Scheduled(cron = "0 0 7 * * ?")
    @Transactional
    public void scheduledInventoryCheck() {
        log.info("Starting scheduled inventory freshness check...");
        
        List<InventoryLot> activeLots = inventoryLotRepository.findByIsExpiredFalseAndIsDepletedFalse();
        
        for (InventoryLot lot : activeLots) {
            lot.calculateRemainingDays();
            calculatePriorityScore(lot);
            inventoryLotRepository.save(lot);
        }
        
        log.info("Scheduled inventory freshness check completed. Checked {} lots.", activeLots.size());
    }
    
    @Transactional
    public InventoryLot createInventoryLot(InventoryLotCreateRequest request) {
        Vegetable vegetable = vegetableRepository.findById(request.getVegetableId())
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + request.getVegetableId()));
        
        InventoryLot lot = new InventoryLot();
        lot.setVegetableId(request.getVegetableId());
        lot.setVegetableName(vegetable.getName());
        
        if (request.getLotNumber() != null) {
            lot.setLotNumber(request.getLotNumber());
        } else {
            lot.setLotNumber(generateLotNumber(vegetable.getCode()));
        }
        
        lot.setInitialQuantity(request.getQuantity());
        lot.setCurrentQuantity(request.getQuantity());
        lot.setUnit(request.getUnit() != null ? request.getUnit() : "公斤");
        lot.setPurchasePrice(request.getPurchasePrice());
        lot.setSupplier(request.getSupplier());
        lot.setOriginRegion(request.getOriginRegion());
        
        if (request.getReceivedDateTime() != null) {
            lot.setReceivedDateTime(request.getReceivedDateTime());
            lot.setReceivedDate(request.getReceivedDateTime().toLocalDate());
        } else if (request.getReceivedDate() != null) {
            lot.setReceivedDate(request.getReceivedDate());
        } else {
            lot.setReceivedDate(LocalDate.now());
        }
        
        if (request.getFreshnessHours() != null) {
            lot.setFreshnessHours(request.getFreshnessHours());
            lot.setFreshnessDays((int) Math.ceil((double) request.getFreshnessHours() / 24));
        } else if (request.getFreshnessDays() != null) {
            lot.setFreshnessDays(request.getFreshnessDays());
            lot.setFreshnessHours(request.getFreshnessDays() * 24);
        } else if (vegetable.getFreshnessDays() != null) {
            lot.setFreshnessDays(vegetable.getFreshnessDays());
            lot.setFreshnessHours(vegetable.getFreshnessDays() * 24);
        } else {
            int defaultDays = getDefaultFreshnessDays(vegetable.getCategory());
            lot.setFreshnessDays(defaultDays);
            lot.setFreshnessHours(defaultDays * 24);
        }
        
        if (lot.getReceivedDateTime() != null && lot.getFreshnessHours() != null) {
            lot.setExpiryDateTime(lot.getReceivedDateTime().plusHours(lot.getFreshnessHours()));
            lot.setExpiryDate(lot.getExpiryDateTime().toLocalDate());
        } else if (lot.getReceivedDate() != null && lot.getFreshnessDays() != null) {
            lot.setExpiryDate(lot.getReceivedDate().plusDays(lot.getFreshnessDays()));
        }
        
        lot.setStorageLocation(request.getStorageLocation());
        lot.setLotStatus("ACTIVE");
        lot.setIsExpired(false);
        lot.setIsDepleted(false);
        
        lot.calculateRemainingDays();
        calculatePriorityScore(lot);
        
        return inventoryLotRepository.save(lot);
    }
    
    private String generateLotNumber(String vegetableCode) {
        String dateStr = LocalDate.now().toString().replace("-", "");
        String random = String.format("%04d", new Random().nextInt(10000));
        return vegetableCode + "-" + dateStr + "-" + random;
    }
    
    private int getDefaultFreshnessDays(String category) {
        if (category == null) return 5;
        String cat = category.toLowerCase();
        if (cat.contains("叶菜")) return 3;
        if (cat.contains("瓜类")) return 7;
        if (cat.contains("根茎")) return 14;
        if (cat.contains("茄果")) return 5;
        if (cat.contains("豆类")) return 4;
        return 5;
    }
    
    private void calculatePriorityScore(InventoryLot lot) {
        if (lot.getRemainingDays() == null || lot.getFreshnessDays() == null) {
            lot.setPriorityScore(BigDecimal.ZERO);
            return;
        }
        
        BigDecimal daysRatio = BigDecimal.valueOf(lot.getRemainingDays())
            .divide(BigDecimal.valueOf(Math.max(1, lot.getFreshnessDays())), 4, RoundingMode.HALF_UP);
        
        BigDecimal quantityFactor = BigDecimal.ONE;
        if (lot.getCurrentQuantity() != null) {
            if (lot.getCurrentQuantity().compareTo(BigDecimal.valueOf(100)) > 0) {
                quantityFactor = BigDecimal.valueOf(1.5);
            } else if (lot.getCurrentQuantity().compareTo(BigDecimal.valueOf(50)) > 0) {
                quantityFactor = BigDecimal.valueOf(1.2);
            }
        }
        
        BigDecimal urgencyScore = BigDecimal.ONE.subtract(daysRatio).multiply(BigDecimal.valueOf(100));
        BigDecimal priorityScore = urgencyScore.multiply(quantityFactor);
        
        priorityScore = priorityScore.min(BigDecimal.valueOf(100));
        priorityScore = priorityScore.max(BigDecimal.ZERO);
        
        lot.setPriorityScore(priorityScore.setScale(2, RoundingMode.HALF_UP));
    }
    
    @Cacheable(value = "inventory", key = "'firstOut_' + T(java.time.LocalDate).now().toString()")
    public FirstOutSummary getFirstOutList() {
        FirstOutSummary summary = new FirstOutSummary();
        summary.setAnalysisDate(LocalDate.now());
        
        List<InventoryLot> activeLots = inventoryLotRepository.findAllActiveOrderByRemainingHours();
        
        Map<Long, List<InventoryLot>> lotsByVegetable = activeLots.stream()
            .collect(Collectors.groupingBy(InventoryLot::getVegetableId));
        
        List<FirstOutListDTO> urgentItems = new ArrayList<>();
        List<FirstOutListDTO> normalItems = new ArrayList<>();
        
        int totalLots = 0;
        int expiringLots = 0;
        BigDecimal expiringQuantity = BigDecimal.ZERO;
        BigDecimal estimatedLoss = BigDecimal.ZERO;
        
        for (Map.Entry<Long, List<InventoryLot>> entry : lotsByVegetable.entrySet()) {
            Long vegetableId = entry.getKey();
            List<InventoryLot> lots = entry.getValue();
            
            Optional<Vegetable> vegetableOpt = vegetableRepository.findById(vegetableId);
            if (vegetableOpt.isEmpty()) continue;
            
            Vegetable vegetable = vegetableOpt.get();
            
            FirstOutListDTO dto = new FirstOutListDTO();
            dto.setVegetableId(vegetableId);
            dto.setVegetableName(vegetable.getName());
            dto.setCategory(vegetable.getCategory());
            dto.setFreshnessDays(vegetable.getFreshnessDays());
            
            InventoryLot firstLot = lots.get(0);
            dto.setTotalRemainingDays(firstLot.getRemainingDays());
            dto.setTotalRemainingHours(firstLot.getRemainingHours());
            dto.setIsMustClearTonight(firstLot.getIsMustClearTonight());
            dto.setMustClearTag(firstLot.getMustClearTag());
            
            if (firstLot.getRemainingHours() != null) {
                long hours = firstLot.getRemainingHours();
                if (hours <= 6) {
                    dto.setUrgency("MUST_CLEAR");
                } else if (hours <= 12) {
                    dto.setUrgency("URGENT");
                } else if (hours <= 24) {
                    dto.setUrgency("WARNING");
                } else {
                    dto.setUrgency("NORMAL");
                }
            }
            
            BigDecimal totalQuantity = lots.stream()
                .map(InventoryLot::getCurrentQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            dto.setTotalCurrentQuantity(totalQuantity);
            
            BigDecimal maxPriority = lots.stream()
                .map(InventoryLot::getPriorityScore)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
            dto.setPriorityScore(maxPriority);
            
            BigDecimal predictedDailySales = calculatePredictedDailySales(vegetableId);
            dto.setPredictedDailySales(predictedDailySales);
            dto.setPredicted7DaysSales(predictedDailySales.multiply(BigDecimal.valueOf(7)));
            
            boolean isMustClearTonight = firstLot.getIsMustClearTonight() != null 
                && firstLot.getIsMustClearTonight();
            boolean needsUrgent = isMustClearTonight || 
                (firstLot.getRemainingDays() != null && firstLot.getRemainingDays() <= URGENCY_THRESHOLD_DAYS);
            dto.setNeedsUrgentSale(needsUrgent);
            
            if (needsUrgent) {
                expiringLots += lots.size();
                expiringQuantity = expiringQuantity.add(totalQuantity);
                
                int remainingForCalculation = firstLot.getRemainingDays() != null 
                    ? firstLot.getRemainingDays() 
                    : (firstLot.getRemainingHours() != null 
                        ? (int) Math.max(1, Math.ceil((double) firstLot.getRemainingHours() / 24))
                        : 3);
                
                BigDecimal unsoldAfterExpiry = calculateUnsoldAfterExpiry(
                    totalQuantity, remainingForCalculation, predictedDailySales);
                estimatedLoss = estimatedLoss.add(unsoldAfterExpiry.multiply(
                    firstLot.getPurchasePrice() != null ? firstLot.getPurchasePrice() : BigDecimal.valueOf(5)
                ));
            }
            
            if (isMustClearTonight) {
                dto.setRecommendedAction(generateMustClearRecommendation(vegetable, firstLot));
                dto.setBroadcastScriptContent(generateBroadcastContent(vegetable, firstLot));
                urgentItems.add(0, dto);
            } else if (needsUrgent) {
                dto.setRecommendedAction(generateUrgentRecommendation(vegetable, firstLot.getRemainingDays()));
                urgentItems.add(dto);
            } else {
                dto.setRecommendedAction(generateNormalRecommendation(vegetable, firstLot.getRemainingDays()));
                normalItems.add(dto);
            }
            
            dto.setLots(lots.stream().map(this::convertToLotDTO).collect(Collectors.toList()));
            totalLots += lots.size();
        }
        
        summary.setTotalLots(totalLots);
        summary.setExpiringLots(expiringLots);
        summary.setExpiringQuantity(expiringQuantity);
        summary.setEstimatedLoss(estimatedLoss.setScale(2, RoundingMode.HALF_UP));
        
        urgentItems.sort(Comparator.comparing(dto -> {
            if (dto.getTotalRemainingHours() != null) {
                return dto.getTotalRemainingHours();
            }
            return dto.getTotalRemainingDays() != null ? Long.valueOf(dto.getTotalRemainingDays() * 24) : Long.MAX_VALUE;
        }));
        normalItems.sort(Comparator.comparing(dto -> {
            if (dto.getTotalRemainingHours() != null) {
                return dto.getTotalRemainingHours();
            }
            return dto.getTotalRemainingDays() != null ? Long.valueOf(dto.getTotalRemainingDays() * 24) : Long.MAX_VALUE;
        }));
        
        summary.setUrgentItems(urgentItems);
        summary.setNormalItems(normalItems);
        
        return summary;
    }
    
    private String generateMustClearRecommendation(Vegetable vegetable, InventoryLot lot) {
        Long remainingHours = lot.getRemainingHours();
        if (remainingHours == null) {
            remainingHours = 6L;
        }
        
        if (remainingHours <= 3) {
            return String.format("【极度紧急】%s剩余可售时间仅%d小时！必须今晚清库！建议：立即启动买一送一活动，" +
                "配合组合套餐快速清库，安排专人重点推荐，必要时启动员工内购通道。", 
                vegetable.getName(), remainingHours);
        }
        
        return String.format("【今晚必清】%s剩余可售时间仅%d小时，低于6小时阈值！建议：" +
            "立即设置50%折扣或买一送一，线上线下联动促销，配合店内广播反复播报，优先推荐给会员客户。", 
            vegetable.getName(), remainingHours);
    }
    
    private String generateBroadcastContent(Vegetable vegetable, InventoryLot lot) {
        Long remainingHours = lot.getRemainingHours();
        if (remainingHours == null) remainingHours = 6L;
        
        BigDecimal price = lot.getPurchasePrice();
        double originalPrice = price != null ? price.doubleValue() : 8.0;
        double discountedPrice = originalPrice * 0.5;
        
        return String.format(
            "各位顾客朋友们，请注意！今日特价推荐：新鲜%s即将过保质期，" +
            "现在推出限时特惠活动！原价%.1f元/公斤，现价仅需%.1f元/公斤！" +
            "数量有限，先到先得，请抓紧时间选购！",
            vegetable.getName(), originalPrice, discountedPrice
        );
    }
    
    private BigDecimal calculatePredictedDailySales(Long vegetableId) {
        try {
            LocalDateTime endTime = LocalDate.now().atStartOfDay();
            LocalDateTime startTime = endTime.minusDays(30);
            
            List<SalesData> salesData = salesDataRepository
                .findByVegetableIdAndSaleTimeBetween(vegetableId, startTime, endTime);
            
            if (salesData.isEmpty()) {
                return BigDecimal.valueOf(20);
            }
            
            BigDecimal totalQuantity = salesData.stream()
                .map(SalesData::getQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            Map<LocalDate, List<SalesData>> salesByDate = salesData.stream()
                .collect(Collectors.groupingBy(s -> s.getSaleTime().toLocalDate()));
            
            int daysWithSales = salesByDate.size();
            
            if (daysWithSales == 0) return BigDecimal.valueOf(20);
            
            return totalQuantity.divide(BigDecimal.valueOf(daysWithSales), 2, RoundingMode.HALF_UP);
            
        } catch (Exception e) {
            log.warn("Failed to calculate predicted daily sales: {}", e.getMessage());
            return BigDecimal.valueOf(20);
        }
    }
    
    private BigDecimal calculateUnsoldAfterExpiry(BigDecimal stock, Integer remainingDays, BigDecimal dailySales) {
        if (remainingDays == null || remainingDays <= 0) return stock;
        
        BigDecimal expectedSales = dailySales.multiply(BigDecimal.valueOf(remainingDays));
        BigDecimal unsold = stock.subtract(expectedSales);
        
        return unsold.max(BigDecimal.ZERO);
    }
    
    private String generateUrgentRecommendation(Vegetable vegetable, Integer remainingDays) {
        if (remainingDays == null || remainingDays <= 0) {
            return String.format("【紧急】%s已过期！请立即处理，停止销售并启动报损流程。", vegetable.getName());
        }
        if (remainingDays <= 1) {
            return String.format("【紧急】%s仅剩%d天保质期！建议：启动买一送一或大幅折扣促销，搭配组合套餐快速清库。", 
                vegetable.getName(), remainingDays);
        }
        return String.format("【警告】%s仅剩%d天保质期！建议：设置限时特惠，线上线下联动促销，优先推荐给会员客户。", 
            vegetable.getName(), remainingDays);
    }
    
    private String generateNormalRecommendation(Vegetable vegetable, Integer remainingDays) {
        if (remainingDays == null) {
            return String.format("%s库存正常，请按常规销售策略执行。", vegetable.getName());
        }
        if (remainingDays <= WARNING_THRESHOLD_DAYS) {
            return String.format("%s库存剩余%d天保质期，建议：开始关注销售进度，可适当增加展示位置。", 
                vegetable.getName(), remainingDays);
        }
        return String.format("%s库存剩余%d天保质期，销售压力较小，可按常规策略执行。", 
            vegetable.getName(), remainingDays);
    }
    
    @Cacheable(value = "inventory", key = "'expiring_' + #days + '_' + T(java.time.LocalDate).now().toString()")
    public List<InventoryLotDTO> getExpiringLots(int days) {
        List<InventoryLot> lots = inventoryLotRepository.findExpiringSoon(days);
        
        return lots.stream()
            .map(this::convertToLotDTO)
            .collect(Collectors.toList());
    }
    
    @Transactional
    public InventoryLot updateLotQuantity(Long lotId, BigDecimal newQuantity) {
        InventoryLot lot = inventoryLotRepository.findById(lotId)
            .orElseThrow(() -> new RuntimeException("Lot not found: " + lotId));
        
        lot.setCurrentQuantity(newQuantity);
        
        if (newQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            lot.setIsDepleted(true);
            lot.setDepletedDate(LocalDate.now());
            lot.setLotStatus("DEPLETED");
        }
        
        return inventoryLotRepository.save(lot);
    }
    
    public Optional<InventoryLotDTO> getLotById(Long lotId) {
        return inventoryLotRepository.findById(lotId).map(this::convertToLotDTO);
    }
    
    public List<InventoryLotDTO> getLotsByVegetable(Long vegetableId) {
        List<InventoryLot> lots = inventoryLotRepository.findActiveByVegetableIdOrderByExpiry(vegetableId);
        
        return lots.stream()
            .map(this::convertToLotDTO)
            .collect(Collectors.toList());
    }
    
    private InventoryLotDTO convertToLotDTO(InventoryLot lot) {
        InventoryLotDTO dto = new InventoryLotDTO();
        dto.setId(lot.getId());
        dto.setVegetableId(lot.getVegetableId());
        dto.setVegetableName(lot.getVegetableName());
        dto.setLotNumber(lot.getLotNumber());
        dto.setInitialQuantity(lot.getInitialQuantity());
        dto.setCurrentQuantity(lot.getCurrentQuantity());
        dto.setUnit(lot.getUnit());
        dto.setPurchasePrice(lot.getPurchasePrice());
        dto.setSupplier(lot.getSupplier());
        dto.setOriginRegion(lot.getOriginRegion());
        dto.setReceivedDate(lot.getReceivedDate());
        dto.setReceivedDateTime(lot.getReceivedDateTime());
        dto.setExpiryDate(lot.getExpiryDate());
        dto.setExpiryDateTime(lot.getExpiryDateTime());
        dto.setFreshnessDays(lot.getFreshnessDays());
        dto.setFreshnessHours(lot.getFreshnessHours());
        dto.setRemainingDays(lot.getRemainingDays());
        dto.setRemainingHours(lot.getRemainingHours());
        dto.setFreshnessPercent(lot.getFreshnessPercent());
        dto.setStorageLocation(lot.getStorageLocation());
        dto.setLotStatus(lot.getLotStatus());
        dto.setPriorityScore(lot.getPriorityScore());
        dto.setIsExpired(lot.getIsExpired());
        dto.setIsDepleted(lot.getIsDepleted());
        dto.setLossQuantity(lot.getLossQuantity());
        dto.setIsMustClearTonight(lot.getIsMustClearTonight());
        dto.setMustClearTag(lot.getMustClearTag());
        dto.setBroadcastTriggered(lot.getBroadcastTriggered());
        dto.setBroadcastTriggeredAt(lot.getBroadcastTriggeredAt());
        
        if (lot.getRemainingHours() != null) {
            long hours = lot.getRemainingHours();
            if (hours <= 6) {
                dto.setUrgency("MUST_CLEAR");
            } else if (hours <= 12) {
                dto.setUrgency("URGENT");
            } else if (hours <= 24) {
                dto.setUrgency("WARNING");
            } else {
                dto.setUrgency("NORMAL");
            }
        }
        
        return dto;
    }
    
    public Map<String, Object> getInventoryStats() {
        Map<String, Object> stats = new HashMap<>();
        
        List<InventoryLot> activeLots = inventoryLotRepository.findByIsExpiredFalseAndIsDepletedFalse();
        List<InventoryLot> expiringSoon = inventoryLotRepository.findExpiringSoon(URGENCY_THRESHOLD_DAYS);
        
        BigDecimal totalStock = activeLots.stream()
            .map(InventoryLot::getCurrentQuantity)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        BigDecimal expiringStock = expiringSoon.stream()
            .map(InventoryLot::getCurrentQuantity)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        stats.put("totalActiveLots", activeLots.size());
        stats.put("expiringSoonCount", expiringSoon.size());
        stats.put("totalStockQuantity", totalStock);
        stats.put("expiringSoonQuantity", expiringStock);
        stats.put("urgencyThresholdDays", URGENCY_THRESHOLD_DAYS);
        stats.put("warningThresholdDays", WARNING_THRESHOLD_DAYS);
        
        return stats;
    }
}
