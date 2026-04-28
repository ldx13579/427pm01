package com.vegetable.prediction.controller;

import com.vegetable.prediction.dto.AdvancedAnalysisDTO.*;
import com.vegetable.prediction.dto.CommonDTO.ApiResponse;
import com.vegetable.prediction.service.PriceArbitrageService;
import com.vegetable.prediction.service.InventorySchedulingService;
import com.vegetable.prediction.service.WeatherSensitivityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Tag(name = "高级分析", description = "高级业务分析API - 价格预警、保鲜排程、天气敏感性")
@RestController
@RequestMapping("/api/advanced")
@RequiredArgsConstructor
public class AdvancedAnalysisController {
    
    private final PriceArbitrageService priceArbitrageService;
    private final InventorySchedulingService inventorySchedulingService;
    private final WeatherSensitivityService weatherSensitivityService;
    
    // ========== 价格倒挂预警相关接口 ==========
    
    @Operation(summary = "检查价格倒挂并生成预警", description = "对比产地批发价与销地零售价，超过阈值时生成预警")
    @PostMapping("/price-arbitrage/check/{vegetableId}")
    public ResponseEntity<ApiResponse<List<PriceArbitrageAlertDTO>>> checkPriceArbitrage(
            @PathVariable Long vegetableId,
            @RequestBody(required = false) PriceArbitrageCheckRequest request) {
        
        List<PriceArbitrageAlertDTO> alerts = priceArbitrageService.checkPriceArbitrage(
            vegetableId,
            request != null ? request.getOriginMarkets() : null,
            request != null ? request.getDestMarkets() : null,
            request != null ? request.getThresholdPercent() : null
        );
        
        return ResponseEntity.ok(ApiResponse.success(alerts));
    }
    
    @Operation(summary = "获取指定蔬菜的价格倒挂预警", description = "获取未解决的价格倒挂预警列表")
    @GetMapping("/price-arbitrage/alerts/{vegetableId}")
    public ResponseEntity<ApiResponse<List<PriceArbitrageAlertDTO>>> getAlertsByVegetable(
            @PathVariable Long vegetableId) {
        
        List<PriceArbitrageAlertDTO> alerts = priceArbitrageService.getAlertsByVegetable(vegetableId);
        return ResponseEntity.ok(ApiResponse.success(alerts));
    }
    
    @Operation(summary = "获取所有活动价格倒挂预警", description = "获取所有未解决的价格倒挂预警")
    @GetMapping("/price-arbitrage/alerts")
    public ResponseEntity<ApiResponse<List<PriceArbitrageAlertDTO>>> getAllActiveAlerts() {
        List<PriceArbitrageAlertDTO> alerts = priceArbitrageService.getAllActiveAlerts();
        return ResponseEntity.ok(ApiResponse.success(alerts));
    }
    
    @Operation(summary = "获取价格倒挂汇总", description = "获取指定蔬菜的价格倒挂分析汇总")
    @GetMapping("/price-arbitrage/summary/{vegetableId}")
    public ResponseEntity<ApiResponse<PriceArbitrageSummary>> getPriceArbitrageSummary(
            @PathVariable Long vegetableId) {
        
        PriceArbitrageSummary summary = priceArbitrageService.getSummary(vegetableId);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }
    
    @Operation(summary = "标记预警为已解决", description = "将指定的价格倒挂预警标记为已解决")
    @PutMapping("/price-arbitrage/alerts/{alertId}/resolve")
    public ResponseEntity<ApiResponse<Void>> resolveAlert(
            @PathVariable Long alertId,
            @RequestBody(required = false) Map<String, String> body) {
        
        String notes = body != null ? body.get("notes") : null;
        priceArbitrageService.resolveAlert(alertId, notes);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
    
    @Operation(summary = "获取市场配置", description = "获取产地市场和销地市场的配置信息")
    @GetMapping("/price-arbitrage/config")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMarketConfig() {
        Map<String, Object> config = priceArbitrageService.getMarketConfig();
        return ResponseEntity.ok(ApiResponse.success(config));
    }
    
    // ========== 保鲜期动态排程相关接口 ==========
    
    @Operation(summary = "创建库存批次", description = "创建新的蔬菜库存批次记录")
    @PostMapping("/inventory/lots")
    public ResponseEntity<ApiResponse<InventoryLotDTO>> createInventoryLot(
            @RequestBody InventoryLotCreateRequest request) {
        
        var lot = inventorySchedulingService.createInventoryLot(request);
        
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
        dto.setExpiryDate(lot.getExpiryDate());
        dto.setFreshnessDays(lot.getFreshnessDays());
        dto.setRemainingDays(lot.getRemainingDays());
        dto.setFreshnessPercent(lot.getFreshnessPercent());
        dto.setStorageLocation(lot.getStorageLocation());
        dto.setLotStatus(lot.getLotStatus());
        dto.setPriorityScore(lot.getPriorityScore());
        dto.setIsExpired(lot.getIsExpired());
        dto.setIsDepleted(lot.getIsDepleted());
        dto.setLossQuantity(lot.getLossQuantity());
        
        return ResponseEntity.ok(ApiResponse.success(dto));
    }
    
    @Operation(summary = "获取先出库清单", description = "获取按保鲜期排序的优先销售品种清单")
    @GetMapping("/inventory/first-out")
    public ResponseEntity<ApiResponse<FirstOutSummary>> getFirstOutList() {
        FirstOutSummary summary = inventorySchedulingService.getFirstOutList();
        return ResponseEntity.ok(ApiResponse.success(summary));
    }
    
    @Operation(summary = "获取即将过期批次", description = "获取指定天数内即将过期的库存批次")
    @GetMapping("/inventory/expiring")
    public ResponseEntity<ApiResponse<List<InventoryLotDTO>>> getExpiringLots(
            @RequestParam(defaultValue = "7") Integer days) {
        
        List<InventoryLotDTO> lots = inventorySchedulingService.getExpiringLots(days);
        return ResponseEntity.ok(ApiResponse.success(lots));
    }
    
    @Operation(summary = "获取指定蔬菜的库存批次", description = "获取指定蔬菜的所有活跃库存批次")
    @GetMapping("/inventory/lots/{vegetableId}")
    public ResponseEntity<ApiResponse<List<InventoryLotDTO>>> getLotsByVegetable(
            @PathVariable Long vegetableId) {
        
        List<InventoryLotDTO> lots = inventorySchedulingService.getLotsByVegetable(vegetableId);
        return ResponseEntity.ok(ApiResponse.success(lots));
    }
    
    @Operation(summary = "获取库存批次详情", description = "获取指定库存批次的详细信息")
    @GetMapping("/inventory/lots/detail/{lotId}")
    public ResponseEntity<ApiResponse<InventoryLotDTO>> getLotById(
            @PathVariable Long lotId) {
        
        Optional<InventoryLotDTO> lot = inventorySchedulingService.getLotById(lotId);
        return lot.map(dto -> ResponseEntity.ok(ApiResponse.success(dto)))
            .orElse(ResponseEntity.ok(ApiResponse.error("Lot not found")));
    }
    
    @Operation(summary = "更新库存数量", description = "更新库存批次的当前数量（出库后更新）")
    @PutMapping("/inventory/lots/{lotId}/quantity")
    public ResponseEntity<ApiResponse<InventoryLotDTO>> updateLotQuantity(
            @PathVariable Long lotId,
            @RequestBody Map<String, BigDecimal> body) {
        
        BigDecimal newQuantity = body.get("quantity");
        if (newQuantity == null) {
            return ResponseEntity.ok(ApiResponse.error("Quantity is required"));
        }
        
        var lot = inventorySchedulingService.updateLotQuantity(lotId, newQuantity);
        
        InventoryLotDTO dto = new InventoryLotDTO();
        dto.setId(lot.getId());
        dto.setCurrentQuantity(lot.getCurrentQuantity());
        dto.setIsDepleted(lot.getIsDepleted());
        dto.setLotStatus(lot.getLotStatus());
        
        return ResponseEntity.ok(ApiResponse.success(dto));
    }
    
    @Operation(summary = "获取库存统计", description = "获取库存整体统计信息")
    @GetMapping("/inventory/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getInventoryStats() {
        Map<String, Object> stats = inventorySchedulingService.getInventoryStats();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }
    
    // ========== 天气敏感性分析相关接口 ==========
    
    @Operation(summary = "分析天气敏感性", description = "分析指定蔬菜在指定区域的天气敏感性系数")
    @PostMapping("/weather-sensitivity/analyze/{vegetableId}")
    public ResponseEntity<ApiResponse<WeatherSensitivityDTO>> analyzeSensitivity(
            @PathVariable Long vegetableId,
            @RequestBody(required = false) WeatherSensitivityAnalyzeRequest request) {
        
        String regionCode = request != null && request.getRegionCode() != null 
            ? request.getRegionCode() : "华东";
        int historicalDays = request != null && request.getHistoricalDays() != null 
            ? request.getHistoricalDays() : 90;
        
        WeatherSensitivityDTO dto = weatherSensitivityService.analyzeSensitivity(
            vegetableId, regionCode, historicalDays);
        
        return ResponseEntity.ok(ApiResponse.success(dto));
    }
    
    @Operation(summary = "获取最新敏感性分析", description = "获取指定蔬菜的最新天气敏感性分析结果")
    @GetMapping("/weather-sensitivity/latest/{vegetableId}")
    public ResponseEntity<ApiResponse<WeatherSensitivityDTO>> getLatestSensitivity(
            @PathVariable Long vegetableId,
            @RequestParam(required = false) String regionCode) {
        
        if (regionCode == null) regionCode = "华东";
        
        Optional<WeatherSensitivityDTO> sensitivity = 
            weatherSensitivityService.getLatestSensitivity(vegetableId, regionCode);
        
        return sensitivity.map(dto -> ResponseEntity.ok(ApiResponse.success(dto)))
            .orElse(ResponseEntity.ok(ApiResponse.error("No sensitivity data found")));
    }
    
    @Operation(summary = "获取指定区域的敏感性分析", description = "获取指定区域所有蔬菜的天气敏感性分析")
    @GetMapping("/weather-sensitivity/region/{regionCode}")
    public ResponseEntity<ApiResponse<List<WeatherSensitivityDTO>>> getByRegion(
            @PathVariable String regionCode) {
        
        List<WeatherSensitivityDTO> sensitivities = weatherSensitivityService.getByRegion(regionCode);
        return ResponseEntity.ok(ApiResponse.success(sensitivities));
    }
    
    @Operation(summary = "获取主要影响因素", description = "获取影响指定蔬菜销量的主要天气因素")
    @GetMapping("/weather-sensitivity/factors/{vegetableId}")
    public ResponseEntity<ApiResponse<List<WeatherFactorImpact>>> getTopImpactingFactors(
            @PathVariable Long vegetableId) {
        
        List<WeatherFactorImpact> factors = weatherSensitivityService.getTopImpactingFactors(vegetableId);
        return ResponseEntity.ok(ApiResponse.success(factors));
    }
    
    @Operation(summary = "获取极端天气调整建议", description = "获取极端天气情况下的备货调整建议")
    @GetMapping("/weather-sensitivity/extreme-adjustments")
    public ResponseEntity<ApiResponse<List<ExtremeWeatherAdjustment>>> getExtremeWeatherAdjustments(
            @RequestParam(defaultValue = "华东") String regionCode) {
        
        List<ExtremeWeatherAdjustment> adjustments = 
            weatherSensitivityService.getExtremeWeatherAdjustments(regionCode);
        
        return ResponseEntity.ok(ApiResponse.success(adjustments));
    }
    
    @Operation(summary = "获取天气敏感性分析汇总", description = "获取指定区域的天气敏感性分析汇总")
    @GetMapping("/weather-sensitivity/summary")
    public ResponseEntity<ApiResponse<WeatherAnalysisSummary>> getAnalysisSummary(
            @RequestParam(defaultValue = "华东") String regionCode) {
        
        WeatherAnalysisSummary summary = weatherSensitivityService.getAnalysisSummary(regionCode);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }
}
