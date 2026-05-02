package com.vegetable.prediction.controller;

import com.vegetable.prediction.dto.CommonDTO.ApiResponse;
import com.vegetable.prediction.service.PriceAdjustmentService;
import com.vegetable.prediction.service.StoreBroadcastService;
import com.vegetable.prediction.service.ExtremeWeatherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@Slf4j
@Tag(name = "实时预警", description = "驾驶舱顶部飘红预警、实时提醒API")
@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class RealTimeAlertController {
    
    private final PriceAdjustmentService priceAdjustmentService;
    private final StoreBroadcastService storeBroadcastService;
    private final ExtremeWeatherService extremeWeatherService;
    
    @Operation(summary = "获取驾驶舱顶部飘红预警", description = "获取所有需要飘红显示的预警信息（价格倒挂、今晚必清、极端天气）")
    @GetMapping("/dashboard/banner")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDashboardBannerAlerts() {
        log.info("Fetching dashboard banner alerts...");
        
        Map<String, Object> result = new LinkedHashMap<>();
        
        Map<String, Object> priceSummary = priceAdjustmentService.getPriceAdjustmentSummary();
        List<Map<String, Object>> redAlerts = priceAdjustmentService.getDashboardRedAlerts();
        
        Map<String, Object> broadcastSummary = storeBroadcastService.getBroadcastSummary();
        List<Map<String, Object>> mustClearScripts = storeBroadcastService.getMustClearTonightScripts();
        List<Map<String, Object>> inventoryByHours = storeBroadcastService.getInventoryByRemainingHours();
        
        Map<String, Object> weatherSummary = extremeWeatherService.getExtremeWeatherSummary();
        
        result.put("priceAlerts", redAlerts);
        result.put("priceSummary", priceSummary);
        result.put("mustClearScripts", mustClearScripts);
        result.put("broadcastSummary", broadcastSummary);
        result.put("inventoryByHours", inventoryByHours);
        result.put("weatherSummary", weatherSummary);
        
        List<String> bannerMessages = new ArrayList<>();
        List<Map<String, Object>> criticalAlerts = new ArrayList<>();
        boolean hasRedAlerts = false;
        
        if (priceSummary.get("hasRedAlerts") != null && (Boolean) priceSummary.get("hasRedAlerts")) {
            hasRedAlerts = true;
            bannerMessages.add((String) priceSummary.get("alertMessage"));
            
            for (Map<String, Object> alert : redAlerts) {
                Map<String, Object> critical = new LinkedHashMap<>();
                critical.put("type", "PRICE_ARBITRAGE");
                critical.put("level", "RED");
                critical.put("vegetableName", alert.get("vegetableName"));
                critical.put("spreadPercent", alert.get("spreadPercent"));
                critical.put("message", String.format("%s价格倒挂%.1f%%", 
                    alert.get("vegetableName"), alert.get("spreadPercent")));
                critical.put("hasSuggestion", alert.get("hasSuggestion"));
                critical.put("alertData", alert);
                criticalAlerts.add(critical);
            }
        }
        
        if (broadcastSummary.get("hasMustClearTonight") != null && (Boolean) broadcastSummary.get("hasMustClearTonight")) {
            hasRedAlerts = true;
            bannerMessages.add((String) broadcastSummary.get("broadcastMessage"));
            
            for (Map<String, Object> script : mustClearScripts) {
                Map<String, Object> critical = new LinkedHashMap<>();
                critical.put("type", "MUST_CLEAR_TONIGHT");
                critical.put("level", "RED");
                critical.put("vegetableName", script.get("vegetableName"));
                critical.put("remainingHours", script.get("remainingHours"));
                critical.put("message", String.format("%s剩余%d小时需今晚必清", 
                    script.get("vegetableName"), script.get("remainingHours")));
                critical.put("scriptContent", script.get("scriptContent"));
                critical.put("alertData", script);
                criticalAlerts.add(critical);
            }
        }
        
        if (weatherSummary.get("hasExtremeWeather") != null && (Boolean) weatherSummary.get("hasExtremeWeather")) {
            hasRedAlerts = true;
            bannerMessages.add((String) weatherSummary.get("alertMessage"));
            
            Map<String, Object> critical = new LinkedHashMap<>();
            critical.put("type", "EXTREME_WEATHER");
            critical.put("level", "ORANGE");
            critical.put("weatherTypes", weatherSummary.get("extremeWeatherTypes"));
            critical.put("message", weatherSummary.get("alertMessage"));
            critical.put("upcomingCount", weatherSummary.get("upcomingAdjustmentsCount"));
            criticalAlerts.add(critical);
        }
        
        result.put("hasRedAlerts", hasRedAlerts);
        result.put("bannerMessages", bannerMessages);
        result.put("criticalAlerts", criticalAlerts);
        result.put("timestamp", System.currentTimeMillis());
        
        if (hasRedAlerts) {
            log.warn("Dashboard has RED alerts: {} critical alerts found", criticalAlerts.size());
        } else {
            log.info("Dashboard has no RED alerts at this time");
        }
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }
    
    @Operation(summary = "获取价格倒挂飘红预警详情", description = "获取所有价格倒挂超过20%的预警详情")
    @GetMapping("/price-arbitrage")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getPriceArbitrageAlerts() {
        List<Map<String, Object>> alerts = priceAdjustmentService.getDashboardRedAlerts();
        return ResponseEntity.ok(ApiResponse.success(alerts));
    }
    
    @Operation(summary = "获取今晚必清列表", description = "获取所有剩余时间低于6小时需要今晚必清的蔬菜")
    @GetMapping("/must-clear-tonight")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getMustClearTonight() {
        List<Map<String, Object>> scripts = storeBroadcastService.getMustClearTonightScripts();
        return ResponseEntity.ok(ApiResponse.success(scripts));
    }
    
    @Operation(summary = "获取库存按剩余小时排序列表", description = "获取所有库存按剩余可售小时倒序排列")
    @GetMapping("/inventory-by-hours")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getInventoryByRemainingHours() {
        List<Map<String, Object>> inventory = storeBroadcastService.getInventoryByRemainingHours();
        return ResponseEntity.ok(ApiResponse.success(inventory));
    }
    
    @Operation(summary = "触发广播脚本", description = "手动触发店内广播脚本播放")
    @PostMapping("/broadcast/{scriptId}/trigger")
    public ResponseEntity<ApiResponse<Void>> triggerBroadcast(@PathVariable Long scriptId) {
        storeBroadcastService.recordBroadcast(scriptId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
    
    @Operation(summary = "获取极端天气预警", description = "获取未来72小时极端天气预警及备货调整建议")
    @GetMapping("/extreme-weather")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getExtremeWeatherAlerts() {
        Map<String, Object> result = new LinkedHashMap<>();
        
        Map<String, Object> summary = extremeWeatherService.getExtremeWeatherSummary();
        result.put("summary", summary);
        
        if (summary.get("hasExtremeWeather") != null && (Boolean) summary.get("hasExtremeWeather")) {
            result.put("upcomingAdjustments", extremeWeatherService.getUpcomingAdjustments());
            result.put("pendingAdjustments", extremeWeatherService.getPendingAdjustments());
        }
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }
    
    @Operation(summary = "获取实时预警统计", description = "获取所有预警类型的统计数据")
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getAlertSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        
        summary.put("priceAlerts", priceAdjustmentService.getPriceAdjustmentSummary());
        summary.put("broadcastAlerts", storeBroadcastService.getBroadcastSummary());
        summary.put("weatherAlerts", extremeWeatherService.getExtremeWeatherSummary());
        
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("redAlertCount", 
            ((Long) summary.getOrDefault("priceAlerts", Collections.emptyMap()).getOrDefault("redAlertCount", 0L)) +
            ((Long) summary.getOrDefault("broadcastAlerts", Collections.emptyMap()).getOrDefault("mustClearTonightCount", 0L)));
        
        totals.put("extremeWeatherCount", 
            summary.getOrDefault("weatherAlerts", Collections.emptyMap()).getOrDefault("upcomingAdjustmentsCount", 0L));
        
        totals.put("totalPending", 
            ((Long) summary.getOrDefault("priceAlerts", Collections.emptyMap()).getOrDefault("pendingSuggestionsCount", 0L)) +
            ((Long) summary.getOrDefault("broadcastAlerts", Collections.emptyMap()).getOrDefault("pendingBroadcastCount", 0L)) +
            ((Long) summary.getOrDefault("weatherAlerts", Collections.emptyMap()).getOrDefault("pendingAdjustmentsCount", 0L)));
        
        summary.put("totals", totals);
        summary.put("timestamp", System.currentTimeMillis());
        
        return ResponseEntity.ok(ApiResponse.success(summary));
    }
    
    @Operation(summary = "标记调价建议已执行", description = "标记价格调价建议单为已执行状态")
    @PostMapping("/price-suggestion/{suggestionId}/implement")
    public ResponseEntity<ApiResponse<Void>> implementPriceSuggestion(
            @PathVariable Long suggestionId,
            @RequestBody(required = false) Map<String, String> body) {
        
        String implementedBy = body != null ? body.get("implementedBy") : "SYSTEM";
        String resultNotes = body != null ? body.get("resultNotes") : null;
        
        priceAdjustmentService.implementSuggestion(suggestionId, implementedBy, resultNotes);
        
        return ResponseEntity.ok(ApiResponse.success(null));
    }
    
    @Operation(summary = "确认备货调整建议", description = "确认极端天气备货调整建议并通知采购端")
    @PostMapping("/weather-adjustment/{adjustmentId}/accept")
    public ResponseEntity<ApiResponse<Void>> acceptWeatherAdjustment(
            @PathVariable Long adjustmentId,
            @RequestBody(required = false) Map<String, String> body) {
        
        String acceptedBy = body != null ? body.get("acceptedBy") : "SYSTEM";
        String resultNotes = body != null ? body.get("resultNotes") : null;
        String targets = body != null ? body.get("targets") : "采购部";
        
        extremeWeatherService.markNotificationSent(adjustmentId, targets);
        extremeWeatherService.acceptAdjustment(adjustmentId, acceptedBy, resultNotes);
        
        return ResponseEntity.ok(ApiResponse.success(null));
    }
    
    @Operation(summary = "创建手动调价建议", description = "手动创建价格调价建议单")
    @PostMapping("/price-suggestion/create")
    public ResponseEntity<ApiResponse<Void>> createManualPriceSuggestion(
            @RequestBody Map<String, Object> body) {
        
        Long vegetableId = ((Number) body.get("vegetableId")).longValue();
        BigDecimal suggestedDiscount = new BigDecimal(body.get("suggestedDiscount").toString());
        String promotionType = (String) body.get("promotionType");
        String notes = (String) body.getOrDefault("notes", "");
        
        priceAdjustmentService.createManualSuggestion(vegetableId, suggestedDiscount, promotionType, notes);
        
        return ResponseEntity.ok(ApiResponse.success(null));
    }
    
    @Operation(summary = "创建手动广播脚本", description = "手动创建店内广播脚本")
    @PostMapping("/broadcast/create")
    public ResponseEntity<ApiResponse<Void>> createManualBroadcast(
            @RequestBody Map<String, Object> body) {
        
        Long vegetableId = ((Number) body.get("vegetableId")).longValue();
        String vegetableName = (String) body.get("vegetableName");
        String scriptType = (String) body.get("scriptType");
        String scriptContent = (String) body.get("scriptContent");
        String priorityLevel = (String) body.getOrDefault("priorityLevel", "MEDIUM");
        
        storeBroadcastService.createManualScript(vegetableId, vegetableName, scriptType, scriptContent, priorityLevel);
        
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
