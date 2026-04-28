package com.vegetable.prediction.controller;

import com.vegetable.prediction.dto.CommonDTO.ApiResponse;
import com.vegetable.prediction.entity.SystemConfig;
import com.vegetable.prediction.service.SystemConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@Slf4j
@Tag(name = "系统配置", description = "系统配置管理和缓存刷新API")
@RestController
@RequestMapping("/api/config")
@RequiredArgsConstructor
public class SystemConfigController {
    
    private final SystemConfigService systemConfigService;
    
    @Operation(summary = "刷新缓存", description = "刷新所有缓存，包括系统配置和业务数据缓存")
    @PostMapping("/cache/refresh")
    public ResponseEntity<ApiResponse<Map<String, Object>>> refreshCache() {
        log.info("Refreshing all caches...");
        
        systemConfigService.refreshAllCaches();
        
        Map<String, Object> result = Map.of(
            "message", "Cache refreshed successfully",
            "timestamp", System.currentTimeMillis(),
            "cacheNames", "systemConfig, priceArbitrage, weatherSensitivity"
        );
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }
    
    @Operation(summary = "刷新系统配置缓存", description = "仅刷新系统配置缓存")
    @PostMapping("/cache/refresh-config")
    public ResponseEntity<ApiResponse<Map<String, Object>>> refreshConfigCache() {
        log.info("Refreshing system config cache...");
        
        systemConfigService.refreshCache();
        
        Map<String, Object> result = Map.of(
            "message", "System config cache refreshed successfully",
            "timestamp", System.currentTimeMillis()
        );
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }
    
    @Operation(summary = "获取当前配置汇总", description = "获取当前生效的系统配置汇总信息")
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getConfigSummary() {
        Map<String, Object> summary = systemConfigService.getConfigSummary();
        return ResponseEntity.ok(ApiResponse.success(summary));
    }
    
    @Operation(summary = "获取所有配置项", description = "获取所有系统配置项列表")
    @GetMapping("/all")
    public ResponseEntity<ApiResponse<List<SystemConfig>>> getAllConfigs() {
        List<SystemConfig> configs = systemConfigService.getAllConfigs();
        return ResponseEntity.ok(ApiResponse.success(configs));
    }
    
    @Operation(summary = "更新产地市场配置", description = "更新产地市场列表，刷新后立即生效")
    @PutMapping("/origin-markets")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateOriginMarkets(
            @RequestBody List<String> markets) {
        
        if (markets == null || markets.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.error("Origin markets list cannot be empty"));
        }
        
        systemConfigService.updateOriginMarkets(markets);
        systemConfigService.refreshCache();
        
        Map<String, Object> result = Map.of(
            "message", "Origin markets updated successfully",
            "originMarkets", markets
        );
        
        log.info("Origin markets updated: {}", markets);
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }
    
    @Operation(summary = "更新销地市场配置", description = "更新销地市场列表，刷新后立即生效")
    @PutMapping("/dest-markets")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateDestMarkets(
            @RequestBody List<String> markets) {
        
        if (markets == null || markets.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.error("Dest markets list cannot be empty"));
        }
        
        systemConfigService.updateDestMarkets(markets);
        systemConfigService.refreshCache();
        
        Map<String, Object> result = Map.of(
            "message", "Dest markets updated successfully",
            "destMarkets", markets
        );
        
        log.info("Dest markets updated: {}", markets);
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }
    
    @Operation(summary = "更新市场区域映射", description = "更新市场到区域的映射关系")
    @PutMapping("/market-region")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateMarketRegion(
            @RequestBody Map<String, String> marketRegion) {
        
        if (marketRegion == null || marketRegion.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.error("Market region mapping cannot be empty"));
        }
        
        for (Map.Entry<String, String> entry : marketRegion.entrySet()) {
            systemConfigService.updateMarketRegion(entry.getKey(), entry.getValue());
        }
        systemConfigService.refreshCache();
        
        Map<String, Object> result = Map.of(
            "message", "Market region mapping updated successfully",
            "marketRegionMap", marketRegion
        );
        
        log.info("Market region mapping updated: {}", marketRegion);
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }
    
    @Operation(summary = "更新价格倒挂阈值", description = "更新价格倒挂的默认阈值百分比")
    @PutMapping("/threshold")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateThreshold(
            @RequestBody Map<String, Object> body) {
        
        Object value = body.get("thresholdPercent");
        if (value == null) {
            return ResponseEntity.ok(ApiResponse.error("thresholdPercent is required"));
        }
        
        String thresholdStr = value.toString();
        systemConfigService.updateConfig("arbitrage.default_threshold_percent", thresholdStr);
        systemConfigService.refreshCache();
        
        Map<String, Object> result = Map.of(
            "message", "Threshold updated successfully",
            "thresholdPercent", thresholdStr
        );
        
        log.info("Price arbitrage threshold updated: {}", thresholdStr);
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }
    
    @Operation(summary = "开关价格倒挂预警", description = "启用或禁用价格倒挂预警功能")
    @PutMapping("/enabled")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateEnabled(
            @RequestBody Map<String, Boolean> body) {
        
        Boolean enabled = body.get("enabled");
        if (enabled == null) {
            return ResponseEntity.ok(ApiResponse.error("enabled is required"));
        }
        
        systemConfigService.updateConfig("arbitrage.enabled", enabled.toString());
        systemConfigService.refreshCache();
        
        Map<String, Object> result = Map.of(
            "message", "Enabled status updated successfully",
            "enabled", enabled
        );
        
        log.info("Price arbitrage enabled status updated: {}", enabled);
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }
    
    @Operation(summary = "更新单个配置项", description = "更新指定key的配置项值")
    @PutMapping("/{key}")
    public ResponseEntity<ApiResponse<SystemConfig>> updateConfig(
            @PathVariable String key,
            @RequestBody Map<String, String> body) {
        
        String value = body.get("value");
        if (value == null) {
            return ResponseEntity.ok(ApiResponse.error("value is required"));
        }
        
        SystemConfig config = systemConfigService.updateConfig(key, value);
        
        log.info("Config updated: {} = {}", key, value);
        
        return ResponseEntity.ok(ApiResponse.success(config));
    }
    
    @Operation(summary = "获取单个配置项", description = "获取指定key的配置项详情")
    @GetMapping("/{key}")
    public ResponseEntity<ApiResponse<SystemConfig>> getConfig(@PathVariable String key) {
        return systemConfigService.getConfig(key)
            .map(config -> ResponseEntity.ok(ApiResponse.success(config)))
            .orElse(ResponseEntity.ok(ApiResponse.error("Config not found: " + key)));
    }
}
