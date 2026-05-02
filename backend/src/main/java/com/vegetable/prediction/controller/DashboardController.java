package com.vegetable.prediction.controller;

import com.vegetable.prediction.dto.CommonDTO.ApiResponse;
import com.vegetable.prediction.dto.DashboardDTO.*;
import com.vegetable.prediction.service.DashboardService;
import com.vegetable.prediction.service.DataCollectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@Tag(name = "仪表盘", description = "大屏可视化数据API")
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    
    private final DashboardService dashboardService;
    private final DataCollectionService dataCollectionService;
    
    @Operation(summary = "获取销售热力图数据")
    @GetMapping("/heatmap")
    public ResponseEntity<ApiResponse<List<SalesHeatmapPoint>>> getSalesHeatmap(
            @RequestParam(defaultValue = "7") Integer days) {
        List<SalesHeatmapPoint> points = dashboardService.getSalesHeatmap(days);
        return ResponseEntity.ok(ApiResponse.success(points));
    }
    
    @Operation(summary = "获取趋势图表数据")
    @GetMapping("/trend/{vegetableId}/{type}")
    public ResponseEntity<ApiResponse<TrendChartData>> getTrendChartData(
            @PathVariable Long vegetableId,
            @PathVariable String type,
            @RequestParam(defaultValue = "30") Integer days) {
        TrendChartData chartData = dashboardService.getTrendChartData(vegetableId, type, days);
        return ResponseEntity.ok(ApiResponse.success(chartData));
    }
    
    @Operation(summary = "获取ROI仪表盘数据")
    @GetMapping("/roi")
    public ResponseEntity<ApiResponse<ROIDashboard>> getROIDashboard(
            @RequestParam(defaultValue = "30") Integer days) {
        ROIDashboard dashboard = dashboardService.getROIDashboard(days);
        return ResponseEntity.ok(ApiResponse.success(dashboard));
    }
    
    @Operation(summary = "获取实时统计数据")
    @GetMapping("/realtime")
    public ResponseEntity<ApiResponse<RealTimeStats>> getRealTimeStats() {
        RealTimeStats stats = dashboardService.getRealTimeStats();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }
    
    @Operation(summary = "获取产品下钻详情")
    @GetMapping("/drilldown/{vegetableId}")
    public ResponseEntity<ApiResponse<ProductDrillDown>> getProductDrillDown(
            @PathVariable Long vegetableId) {
        ProductDrillDown drillDown = dashboardService.getProductDrillDown(vegetableId);
        return ResponseEntity.ok(ApiResponse.success(drillDown));
    }
    
    @Operation(summary = "手动触发数据采集")
    @PostMapping("/data-collection/run")
    public ResponseEntity<ApiResponse<Void>> runDataCollection() {
        dataCollectionService.collectAllData();
        return ResponseEntity.ok(ApiResponse.success(null));
    }
    
    @Operation(summary = "获取数据采集状态")
    @GetMapping("/data-collection/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCollectionStatus() {
        Map<String, Object> status = dataCollectionService.getCollectionStatus();
        return ResponseEntity.ok(ApiResponse.success(status));
    }
}
