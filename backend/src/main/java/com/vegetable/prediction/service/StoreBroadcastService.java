package com.vegetable.prediction.service;

import com.vegetable.prediction.entity.InventoryLot;
import com.vegetable.prediction.entity.StoreBroadcastScript;
import com.vegetable.prediction.repository.InventoryLotRepository;
import com.vegetable.prediction.repository.StoreBroadcastScriptRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class StoreBroadcastService {
    
    private final StoreBroadcastScriptRepository scriptRepository;
    private final InventoryLotRepository inventoryLotRepository;
    
    private static final long MUST_CLEAR_HOURS_THRESHOLD = 6L;
    private static final long URGENT_HOURS_THRESHOLD = 12L;
    private static final long WARNING_HOURS_THRESHOLD = 24L;
    
    private static final Map<String, String> BROADCAST_TEMPLATES = new LinkedHashMap<>();
    
    static {
        BROADCAST_TEMPLATES.put("MUST_CLEAR_TONIGHT", 
            "各位顾客朋友们，请注意！今日特价推荐：{vegetableName}即将过保质期，" +
            "现在推出限时特惠活动！原价{originalPrice}元/公斤，现价仅需{discountedPrice}元/公斤！" +
            "数量有限，先到先得，请抓紧时间选购！");
        
        BROADCAST_TEMPLATES.put("URGENT_SALE", 
            "亲爱的顾客朋友们，大家好！新鲜的{vegetableName}正在热销中！" +
            "为保证新鲜度，今日特别优惠：购买{vegetableName}享受{discount}折优惠！" +
            "新鲜蔬菜，健康生活，快来选购吧！");
        
        BROADCAST_TEMPLATES.put("COMBO_PROMOTION", 
            "好消息！好消息！今日推荐组合套餐：{vegetableName}搭配任意蔬菜，" +
            "两件立享八折！{vegetableName}新鲜直达，营养丰富，是您健康饮食的首选！" +
            "赶快来选购，错过今天就没这个价了！");
        
        BROADCAST_TEMPLATES.put("MEMBER_SPECIAL", 
            "各位会员朋友们，会员专属福利来了！{vegetableName}会员专享价，" +
            "比普通价优惠{discount}%！还没成为会员的朋友们，现在办理立享优惠！" +
            "{vegetableName}新鲜上市，不容错过！");
        
        BROADCAST_TEMPLATES.put("TIME_LIMITED", 
            "限时特惠！限时特惠！{vegetableName}现在购买立享{discount}折！" +
            "活动仅限今天，数量有限，售完即止！新鲜{vegetableName}，美味健康，" +
            "快把新鲜带回家！");
    }
    
    @Scheduled(cron = "0 0 * * * ?")
    @Transactional
    public void scheduledBroadcastCheck() {
        log.info("Starting scheduled store broadcast check (every hour)...");
        
        List<InventoryLot> pendingTriggers = inventoryLotRepository
            .findByBroadcastTriggeredFalseAndIsMustClearTonightTrue();
        
        log.info("Found {} pending broadcast triggers", pendingTriggers.size());
        
        for (InventoryLot lot : pendingTriggers) {
            try {
                if (lot.getRemainingHours() != null && lot.getRemainingHours() <= MUST_CLEAR_HOURS_THRESHOLD) {
                    generateBroadcastScript(lot, "MUST_CLEAR");
                    
                    lot.setBroadcastTriggered(true);
                    lot.setBroadcastTriggeredAt(LocalDateTime.now());
                    inventoryLotRepository.save(lot);
                }
            } catch (Exception e) {
                log.error("Failed to generate broadcast script for lot: {}", lot.getId(), e);
            }
        }
        
        log.info("Scheduled store broadcast check completed.");
    }
    
    @Transactional
    public StoreBroadcastScript generateBroadcastScript(InventoryLot lot, String priority) {
        Long remainingHours = lot.getRemainingHours();
        if (remainingHours == null) {
            remainingHours = 24L;
        }
        
        String templateCode = determineTemplateCode(remainingHours, priority);
        String scriptType = determineScriptType(remainingHours);
        String priorityLevel = determinePriorityLevel(remainingHours);
        
        String originalPrice = lot.getPurchasePrice() != null 
            ? lot.getPurchasePrice().setScale(0).toString() 
            : "8";
        String discountedPrice = calculateDiscountedPrice(remainingHours, originalPrice);
        String discountPercent = calculateDiscountPercent(remainingHours);
        
        String scriptContent = generateScriptContent(
            templateCode, 
            lot.getVegetableName(),
            originalPrice,
            discountedPrice,
            discountPercent
        );
        
        StoreBroadcastScript script = new StoreBroadcastScript();
        script.setVegetableId(lot.getVegetableId());
        script.setVegetableName(lot.getVegetableName());
        script.setLotNumber(lot.getLotNumber());
        script.setRemainingHours(remainingHours.intValue());
        script.setScriptType(scriptType);
        script.setScriptContent(scriptContent);
        script.setScriptTemplateCode(templateCode);
        script.setTriggerReason(generateTriggerReason(lot, remainingHours));
        script.setPriorityLevel(priorityLevel);
        script.setSuggestedBroadcastTimes(determineBroadcastTimes(priorityLevel));
        script.setSuggestedBroadcastIntervalMinutes(determineBroadcastInterval(priorityLevel));
        script.setIsBroadcasted(false);
        script.setBroadcastCount(0);
        script.setBroadcastStatus("PENDING");
        script.setTriggerDate(LocalDate.now());
        script.setExpireAt(calculateExpireTime(remainingHours));
        script.setNotes(generateNotes(lot, remainingHours));
        
        return scriptRepository.save(script);
    }
    
    private String determineTemplateCode(Long remainingHours, String priority) {
        if ("MUST_CLEAR".equals(priority) || remainingHours <= MUST_CLEAR_HOURS_THRESHOLD) {
            return "MUST_CLEAR_TONIGHT";
        } else if (remainingHours <= URGENT_HOURS_THRESHOLD) {
            return "TIME_LIMITED";
        } else if (remainingHours <= WARNING_HOURS_THRESHOLD) {
            return "URGENT_SALE";
        }
        return "MEMBER_SPECIAL";
    }
    
    private String determineScriptType(Long remainingHours) {
        if (remainingHours <= MUST_CLEAR_HOURS_THRESHOLD) {
            return "今晚必清";
        } else if (remainingHours <= URGENT_HOURS_THRESHOLD) {
            return "紧急促销";
        } else if (remainingHours <= WARNING_HOURS_THRESHOLD) {
            return "限时特惠";
        }
        return "常规促销";
    }
    
    private String determinePriorityLevel(Long remainingHours) {
        if (remainingHours <= MUST_CLEAR_HOURS_THRESHOLD) {
            return "CRITICAL";
        } else if (remainingHours <= URGENT_HOURS_THRESHOLD) {
            return "HIGH";
        } else if (remainingHours <= WARNING_HOURS_THRESHOLD) {
            return "MEDIUM";
        }
        return "LOW";
    }
    
    private Integer determineBroadcastTimes(String priorityLevel) {
        return switch (priorityLevel) {
            case "CRITICAL" -> 12;
            case "HIGH" -> 8;
            case "MEDIUM" -> 6;
            default -> 4;
        };
    }
    
    private Integer determineBroadcastInterval(String priorityLevel) {
        return switch (priorityLevel) {
            case "CRITICAL" -> 15;
            case "HIGH" -> 20;
            case "MEDIUM" -> 30;
            default -> 60;
        };
    }
    
    private String calculateDiscountedPrice(Long remainingHours, String originalPrice) {
        try {
            double price = Double.parseDouble(originalPrice);
            double discount = calculateDiscountFactor(remainingHours);
            double discounted = price * discount;
            return String.format("%.1f", discounted);
        } catch (NumberFormatException e) {
            return String.format("%.1f", Double.parseDouble(originalPrice) * 0.7);
        }
    }
    
    private String calculateDiscountPercent(Long remainingHours) {
        double discount = (1 - calculateDiscountFactor(remainingHours)) * 100;
        return String.format("%.0f", discount);
    }
    
    private double calculateDiscountFactor(Long remainingHours) {
        if (remainingHours <= MUST_CLEAR_HOURS_THRESHOLD) {
            return 0.5;
        } else if (remainingHours <= URGENT_HOURS_THRESHOLD) {
            return 0.6;
        } else if (remainingHours <= WARNING_HOURS_THRESHOLD) {
            return 0.75;
        }
        return 0.85;
    }
    
    private LocalDateTime calculateExpireTime(Long remainingHours) {
        return LocalDateTime.now().plusHours(remainingHours);
    }
    
    private String generateScriptContent(String templateCode, String vegetableName, 
            String originalPrice, String discountedPrice, String discountPercent) {
        
        String template = BROADCAST_TEMPLATES.getOrDefault(templateCode, 
            BROADCAST_TEMPLATES.get("MUST_CLEAR_TONIGHT"));
        
        String content = template
            .replace("{vegetableName}", vegetableName)
            .replace("{originalPrice}", originalPrice)
            .replace("{discountedPrice}", discountedPrice)
            .replace("{discount}", discountPercent);
        
        return content;
    }
    
    private String generateTriggerReason(InventoryLot lot, Long remainingHours) {
        if (remainingHours <= MUST_CLEAR_HOURS_THRESHOLD) {
            return String.format("%s剩余可售时间仅%d小时，低于6小时阈值，触发今晚必清广播", 
                lot.getVegetableName(), remainingHours);
        } else if (remainingHours <= URGENT_HOURS_THRESHOLD) {
            return String.format("%s剩余可售时间%d小时，低于12小时阈值，触发紧急促销广播", 
                lot.getVegetableName(), remainingHours);
        }
        return String.format("%s剩余可售时间%d小时，接近保质期，触发限时特惠广播", 
            lot.getVegetableName(), remainingHours);
    }
    
    private String generateNotes(InventoryLot lot, Long remainingHours) {
        return String.format(
            "批次号：%s | 入库时间：%s | 保质期：%d小时 | 剩余时间：%d小时 | " +
            "当前库存：%s公斤 | 采购单价：%s元/公斤",
            lot.getLotNumber(),
            lot.getReceivedDateTime() != null ? lot.getReceivedDateTime().toString() : lot.getReceivedDate().toString(),
            lot.getFreshnessHours() != null ? lot.getFreshnessHours() : (lot.getFreshnessDays() != null ? lot.getFreshnessDays() * 24 : 72),
            remainingHours,
            lot.getCurrentQuantity() != null ? lot.getCurrentQuantity().toString() : "0",
            lot.getPurchasePrice() != null ? lot.getPurchasePrice().toString() : "0"
        );
    }
    
    @Cacheable(value = "broadcast", key = "'pendingScripts'")
    public List<StoreBroadcastScript> getPendingScripts() {
        return scriptRepository.findByIsBroadcastedFalse();
    }
    
    @Cacheable(value = "broadcast", key = "'urgentScripts_' + #hours")
    public List<StoreBroadcastScript> getUrgentScripts(int hours) {
        return scriptRepository.findUrgentScripts(hours);
    }
    
    @Cacheable(value = "broadcast", key = "'mustClearScripts_' + T(java.time.LocalDate).now().toString()")
    public List<Map<String, Object>> getMustClearTonightScripts() {
        List<StoreBroadcastScript> scripts = scriptRepository.findUrgentScripts((int) MUST_CLEAR_HOURS_THRESHOLD);
        
        List<Map<String, Object>> result = new ArrayList<>();
        
        for (StoreBroadcastScript script : scripts) {
            Map<String, Object> scriptMap = new LinkedHashMap<>();
            scriptMap.put("id", script.getId());
            scriptMap.put("vegetableId", script.getVegetableId());
            scriptMap.put("vegetableName", script.getVegetableName());
            scriptMap.put("lotNumber", script.getLotNumber());
            scriptMap.put("remainingHours", script.getRemainingHours());
            scriptMap.put("scriptType", script.getScriptType());
            scriptMap.put("scriptContent", script.getScriptContent());
            scriptMap.put("scriptTemplateCode", script.getScriptTemplateCode());
            scriptMap.put("triggerReason", script.getTriggerReason());
            scriptMap.put("priorityLevel", script.getPriorityLevel());
            scriptMap.put("suggestedBroadcastTimes", script.getSuggestedBroadcastTimes());
            scriptMap.put("suggestedBroadcastIntervalMinutes", script.getSuggestedBroadcastIntervalMinutes());
            scriptMap.put("isBroadcasted", script.getIsBroadcasted());
            scriptMap.put("broadcastCount", script.getBroadcastCount());
            scriptMap.put("broadcastStatus", script.getBroadcastStatus());
            scriptMap.put("triggerDate", script.getTriggerDate());
            scriptMap.put("expireAt", script.getExpireAt());
            scriptMap.put("isMustClearTonight", 
                script.getRemainingHours() != null && script.getRemainingHours() <= MUST_CLEAR_HOURS_THRESHOLD);
            scriptMap.put("mustClearTag", 
                script.getRemainingHours() != null && script.getRemainingHours() <= MUST_CLEAR_HOURS_THRESHOLD 
                    ? "今晚必清" : null);
            
            result.add(scriptMap);
        }
        
        log.debug("Found {} must-clear-tonight scripts", result.size());
        return result;
    }
    
    @Transactional
    @CacheEvict(value = "broadcast", allEntries = true)
    public void recordBroadcast(Long scriptId) {
        StoreBroadcastScript script = scriptRepository.findById(scriptId)
            .orElseThrow(() -> new RuntimeException("Script not found: " + scriptId));
        
        script.setIsBroadcasted(true);
        script.setBroadcastCount((script.getBroadcastCount() == null ? 0 : script.getBroadcastCount()) + 1);
        
        if (script.getFirstBroadcastAt() == null) {
            script.setFirstBroadcastAt(LocalDateTime.now());
        }
        script.setLastBroadcastAt(LocalDateTime.now());
        
        int currentCount = script.getBroadcastCount();
        int suggestedCount = script.getSuggestedBroadcastTimes() != null ? script.getSuggestedBroadcastTimes() : 6;
        
        if (currentCount >= suggestedCount) {
            script.setBroadcastStatus("COMPLETED");
        } else {
            script.setBroadcastStatus("ONGOING");
        }
        
        scriptRepository.save(script);
        
        log.info("Broadcast recorded: scriptId={}, count={}", scriptId, currentCount);
    }
    
    @Transactional
    @CacheEvict(value = "broadcast", allEntries = true)
    public StoreBroadcastScript createManualScript(Long vegetableId, String vegetableName,
            String scriptType, String scriptContent, String priorityLevel) {
        
        StoreBroadcastScript script = new StoreBroadcastScript();
        script.setVegetableId(vegetableId);
        script.setVegetableName(vegetableName);
        script.setScriptType(scriptType);
        script.setScriptContent(scriptContent);
        script.setScriptTemplateCode("MANUAL");
        script.setTriggerReason("手动创建广播脚本");
        script.setPriorityLevel(priorityLevel != null ? priorityLevel : "MEDIUM");
        script.setSuggestedBroadcastTimes(6);
        script.setSuggestedBroadcastIntervalMinutes(30);
        script.setIsBroadcasted(false);
        script.setBroadcastCount(0);
        script.setBroadcastStatus("PENDING");
        script.setTriggerDate(LocalDate.now());
        script.setExpireAt(LocalDateTime.now().plusDays(1));
        
        return scriptRepository.save(script);
    }
    
    public Map<String, Object> getBroadcastSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        
        long pendingCount = scriptRepository.countPendingBroadcasts();
        long mustClearCount = inventoryLotRepository.countMustClearTonight();
        long pendingTriggers = inventoryLotRepository.countPendingBroadcastTriggers();
        
        summary.put("pendingBroadcastCount", pendingCount);
        summary.put("mustClearTonightCount", mustClearCount);
        summary.put("pendingTriggerCount", pendingTriggers);
        summary.put("mustClearThresholdHours", MUST_CLEAR_HOURS_THRESHOLD);
        summary.put("urgentThresholdHours", URGENT_HOURS_THRESHOLD);
        summary.put("lastCheckTime", LocalDateTime.now());
        
        if (mustClearCount > 0) {
            summary.put("hasMustClearTonight", true);
            summary.put("broadcastMessage", 
                String.format("有%d个蔬菜品种需要今晚必清，请及时处理并启动广播促销！", mustClearCount));
        } else {
            summary.put("hasMustClearTonight", false);
            summary.put("broadcastMessage", "暂无需要今晚必清的蔬菜品种");
        }
        
        return summary;
    }
    
    @Cacheable(value = "broadcast", key = "'inventoryByHours_' + T(java.time.LocalDate).now().toString()")
    public List<Map<String, Object>> getInventoryByRemainingHours() {
        List<InventoryLot> lots = inventoryLotRepository.findAllActiveOrderByRemainingHours();
        
        List<Map<String, Object>> result = new ArrayList<>();
        
        for (InventoryLot lot : lots) {
            if (lot.getRemainingHours() == null || lot.getRemainingHours() < 0) continue;
            
            Map<String, Object> lotMap = new LinkedHashMap<>();
            lotMap.put("id", lot.getId());
            lotMap.put("vegetableId", lot.getVegetableId());
            lotMap.put("vegetableName", lot.getVegetableName());
            lotMap.put("lotNumber", lot.getLotNumber());
            lotMap.put("remainingHours", lot.getRemainingHours());
            lotMap.put("remainingDays", lot.getRemainingDays());
            lotMap.put("currentQuantity", lot.getCurrentQuantity());
            lotMap.put("purchasePrice", lot.getPurchasePrice());
            lotMap.put("freshnessPercent", lot.getFreshnessPercent());
            lotMap.put("storageLocation", lot.getStorageLocation());
            lotMap.put("lotStatus", lot.getLotStatus());
            lotMap.put("priorityScore", lot.getPriorityScore());
            lotMap.put("isMustClearTonight", lot.getIsMustClearTonight());
            lotMap.put("mustClearTag", lot.getMustClearTag());
            lotMap.put("broadcastTriggered", lot.getBroadcastTriggered());
            lotMap.put("broadcastTriggeredAt", lot.getBroadcastTriggeredAt());
            
            long hours = lot.getRemainingHours();
            String urgency = "NORMAL";
            if (hours <= MUST_CLEAR_HOURS_THRESHOLD) {
                urgency = "MUST_CLEAR";
            } else if (hours <= URGENT_HOURS_THRESHOLD) {
                urgency = "URGENT";
            } else if (hours <= WARNING_HOURS_THRESHOLD) {
                urgency = "WARNING";
            }
            lotMap.put("urgency", urgency);
            
            result.add(lotMap);
        }
        
        log.debug("Found {} inventory lots sorted by remaining hours", result.size());
        return result;
    }
}
