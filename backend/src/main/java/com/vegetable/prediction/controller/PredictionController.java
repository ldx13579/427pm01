package com.vegetable.prediction.controller;

import com.vegetable.prediction.dto.CommonDTO.ApiResponse;
import com.vegetable.prediction.dto.PredictionDTO.*;
import com.vegetable.prediction.service.PredictionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Tag(name = "预测管理", description = "销量和价格预测API")
@RestController
@RequestMapping("/api/predictions")
@RequiredArgsConstructor
public class PredictionController {
    
    private final PredictionService predictionService;
    
    @Operation(summary = "预测销量")
    @PostMapping("/sales/{vegetableId}")
    public ResponseEntity<ApiResponse<PredictionResponse>> predictSales(
            @PathVariable Long vegetableId,
            @RequestParam(defaultValue = "7") Integer days) {
        PredictionResponse response = predictionService.predictSales(vegetableId, days);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
    
    @Operation(summary = "预测价格")
    @PostMapping("/prices/{vegetableId}")
    public ResponseEntity<ApiResponse<PredictionResponse>> predictPrices(
            @PathVariable Long vegetableId,
            @RequestParam(defaultValue = "7") Integer days) {
        PredictionResponse response = predictionService.predictPrices(vegetableId, days);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
    
    @Operation(summary = "获取最新预测结果")
    @GetMapping("/latest/{vegetableId}/{type}")
    public ResponseEntity<ApiResponse<PredictionResponse>> getLatestPrediction(
            @PathVariable Long vegetableId,
            @PathVariable String type) {
        PredictionResponse response = predictionService.getLatestPrediction(vegetableId, type);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
    
    @Operation(summary = "获取历史预测准确率")
    @GetMapping("/accuracy/{vegetableId}/{type}")
    public ResponseEntity<ApiResponse<List<PredictionComparison>>> getPredictionAccuracy(
            @PathVariable Long vegetableId,
            @PathVariable String type,
            @RequestParam(defaultValue = "30") Integer days) {
        List<PredictionComparison> comparisons = predictionService
            .getPredictionAccuracy(vegetableId, type, days);
        return ResponseEntity.ok(ApiResponse.success(comparisons));
    }
    
    @Operation(summary = "获取历史数据用于图表")
    @GetMapping("/historical/{vegetableId}/{type}")
    public ResponseEntity<ApiResponse<List<HistoricalDataPoint>>> getHistoricalData(
            @PathVariable Long vegetableId,
            @PathVariable String type,
            @RequestParam(defaultValue = "30") Integer days) {
        List<HistoricalDataPoint> data = predictionService
            .getHistoricalDataForChart(vegetableId, type, days);
        return ResponseEntity.ok(ApiResponse.success(data));
    }
}
