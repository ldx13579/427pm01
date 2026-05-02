package com.vegetable.prediction.controller;

import com.vegetable.prediction.dto.CommonDTO.ApiResponse;
import com.vegetable.prediction.dto.MarketingDTO.*;
import com.vegetable.prediction.entity.MarketingRecommendation;
import com.vegetable.prediction.service.MarketingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Tag(name = "营销优化", description = "营销活动优化API")
@RestController
@RequestMapping("/api/marketing")
@RequiredArgsConstructor
public class MarketingController {
    
    private final MarketingService marketingService;
    
    @Operation(summary = "优化促销策略")
    @PostMapping("/optimize")
    public ResponseEntity<ApiResponse<OptimizationResponse>> optimizePromotion(
            @RequestBody OptimizationRequest request) {
        OptimizationResponse response = marketingService.optimizePromotion(request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
    
    @Operation(summary = "获取历史促销分析")
    @GetMapping("/history/{vegetableId}")
    public ResponseEntity<ApiResponse<List<PromotionAnalysis>>> getHistoricalAnalysis(
            @PathVariable Long vegetableId) {
        List<PromotionAnalysis> analysis = marketingService.analyzeHistoricalPromotions(vegetableId);
        return ResponseEntity.ok(ApiResponse.success(analysis));
    }
    
    @Operation(summary = "获取渠道表现")
    @GetMapping("/channels/{vegetableId}")
    public ResponseEntity<ApiResponse<List<ChannelPerformance>>> getChannelPerformance(
            @PathVariable Long vegetableId) {
        List<ChannelPerformance> performance = marketingService.getChannelPerformance(vegetableId);
        return ResponseEntity.ok(ApiResponse.success(performance));
    }
    
    @Operation(summary = "获取最近的营销推荐")
    @GetMapping("/recommendations/{vegetableId}")
    public ResponseEntity<ApiResponse<List<MarketingRecommendation>>> getRecentRecommendations(
            @PathVariable Long vegetableId,
            @RequestParam(defaultValue = "10") Integer limit) {
        List<MarketingRecommendation> recommendations = marketingService
            .getRecentRecommendations(vegetableId, limit);
        return ResponseEntity.ok(ApiResponse.success(recommendations));
    }
    
    @Operation(summary = "审批营销推荐")
    @PutMapping("/recommendations/{id}/approve")
    public ResponseEntity<ApiResponse<Void>> approveRecommendation(@PathVariable Long id) {
        marketingService.approveRecommendation(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
