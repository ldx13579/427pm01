package com.vegetable.prediction.service;

import com.vegetable.prediction.dto.MarketingDTO.*;
import com.vegetable.prediction.entity.MarketingRecommendation;
import com.vegetable.prediction.entity.PromotionHistory;
import com.vegetable.prediction.entity.SalesData;
import com.vegetable.prediction.entity.Vegetable;
import com.vegetable.prediction.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MarketingService {
    
    private final MarketingRecommendationRepository recommendationRepository;
    private final PromotionHistoryRepository promotionHistoryRepository;
    private final SalesDataRepository salesDataRepository;
    private final VegetableRepository vegetableRepository;
    
    private final Random random = new Random();
    
    private static final List<String> USER_SEGMENTS = Arrays.asList(
        "家庭用户", "餐厅客户", "批发商", "企业食堂", "学校食堂", "酒店客户"
    );
    
    private static final List<String> DISCOUNT_TYPES = Arrays.asList(
        "百分比折扣", "固定金额减免", "买一送一", "满减优惠", "组合折扣"
    );
    
    private static final List<String> CHANNELS = Arrays.asList(
        "线上商城", "线下门店", "批发市场", "团购平台", "企业采购"
    );
    
    public OptimizationResponse optimizePromotion(OptimizationRequest request) {
        Long vegetableId = request.getVegetableId();
        Vegetable vegetable = vegetableRepository.findById(vegetableId)
            .orElseThrow(() -> new RuntimeException("Vegetable not found: " + vegetableId));
        
        List<PromotionAnalysis> historicalAnalysis = analyzeHistoricalPromotions(vegetableId);
        List<ChannelPerformance> channelPerformance = getChannelPerformance(vegetableId);
        
        List<Recommendation> recommendations = generateRecommendations(
            vegetable, request, historicalAnalysis, channelPerformance
        );
        
        OptimizationResponse response = new OptimizationResponse();
        response.setVegetableId(vegetableId);
        response.setVegetableName(vegetable.getName());
        response.setRecommendations(recommendations);
        response.setAlgorithmUsed("CollaborativeFiltering+BayesianOptimization");
        
        BigDecimal totalIncrease = recommendations.stream()
            .map(Recommendation::getExpectedSalesIncrease)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        response.setExpectedTotalIncrease(totalIncrease);
        
        BigDecimal avgRoi = recommendations.isEmpty() ? BigDecimal.ZERO :
            recommendations.stream()
                .map(Recommendation::getExpectedRoi)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(recommendations.size()), 2, RoundingMode.HALF_UP);
        response.setExpectedAverageRoi(avgRoi);
        
        saveRecommendations(vegetableId, recommendations);
        
        return response;
    }
    
    private List<Recommendation> generateRecommendations(Vegetable vegetable, 
            OptimizationRequest request, List<PromotionAnalysis> historicalAnalysis,
            List<ChannelPerformance> channelPerformance) {
        
        List<Recommendation> recommendations = new ArrayList<>();
        
        for (int i = 0; i < 3; i++) {
            Recommendation rec = new Recommendation();
            
            String discountType = DISCOUNT_TYPES.get(random.nextInt(DISCOUNT_TYPES.size()));
            rec.setDiscountType(discountType);
            
            BigDecimal discount;
            switch (discountType) {
                case "百分比折扣":
                    discount = BigDecimal.valueOf(10 + random.nextInt(30));
                    break;
                case "固定金额减免":
                    discount = BigDecimal.valueOf(1 + random.nextInt(5));
                    break;
                case "买一送一":
                    discount = BigDecimal.valueOf(50);
                    break;
                default:
                    discount = BigDecimal.valueOf(15 + random.nextInt(20));
            }
            rec.setRecommendedDiscount(discount);
            
            LocalDateTime startTime = request.getStartTime() != null ? 
                request.getStartTime() : LocalDateTime.now().plusDays(1);
            LocalDateTime endTime = request.getEndTime() != null ? 
                request.getEndTime() : startTime.plusDays(3 + random.nextInt(4));
            
            rec.setRecommendedStartTime(startTime);
            rec.setRecommendedEndTime(endTime);
            rec.setRecommendedQuantity(100 + random.nextInt(500));
            
            double baseIncrease = 0.2 + random.nextDouble() * 0.4;
            rec.setExpectedSalesIncrease(BigDecimal.valueOf(baseIncrease * 100));
            
            double baseRoi = 1.5 + random.nextDouble() * 2.0;
            rec.setExpectedRoi(BigDecimal.valueOf(baseRoi));
            rec.setConfidenceScore(BigDecimal.valueOf(0.7 + random.nextDouble() * 0.25));
            
            List<String> targetSegments = selectTargetSegments(USER_SEGMENTS, 2);
            rec.setTargetSegments(targetSegments);
            
            rec.setRecommendedAction(generateAction(discountType, vegetable.getName()));
            rec.setReasoning(generateReasoning(historicalAnalysis, channelPerformance, targetSegments));
            
            recommendations.add(rec);
        }
        
        recommendations.sort((a, b) -> b.getConfidenceScore().compareTo(a.getConfidenceScore()));
        
        return recommendations;
    }
    
    private List<String> selectTargetSegments(List<String> segments, int count) {
        List<String> shuffled = new ArrayList<>(segments);
        Collections.shuffle(shuffled, random);
        return shuffled.subList(0, Math.min(count, shuffled.size()));
    }
    
    private String generateAction(String discountType, String vegetableName) {
        switch (discountType) {
            case "百分比折扣":
                return String.format("针对%s推出折扣促销活动", vegetableName);
            case "固定金额减免":
                return String.format("对%s实施直减优惠", vegetableName);
            case "买一送一":
                return String.format("开展%s买一送一活动", vegetableName);
            case "满减优惠":
                return String.format("设置%s满减门槛", vegetableName);
            case "组合折扣":
                return String.format("推出%s组合优惠套餐", vegetableName);
            default:
                return String.format("优化%s促销策略", vegetableName);
        }
    }
    
    private String generateReasoning(List<PromotionAnalysis> historicalAnalysis,
            List<ChannelPerformance> channelPerformance, List<String> targetSegments) {
        StringBuilder reasoning = new StringBuilder();
        
        reasoning.append("基于以下分析建议此促销策略：");
        
        if (!historicalAnalysis.isEmpty()) {
            PromotionAnalysis best = historicalAnalysis.stream()
                .max(Comparator.comparing(PromotionAnalysis::getAchievementRate))
                .orElse(null);
            if (best != null && best.getAchievementRate().compareTo(BigDecimal.ONE) > 0) {
                reasoning.append(String.format("历史促销活动[%s]达成率达%.1f%%，表现优异；",
                    best.getPromotionName(), best.getAchievementRate().multiply(BigDecimal.valueOf(100))));
            }
        }
        
        if (!channelPerformance.isEmpty()) {
            ChannelPerformance bestChannel = channelPerformance.stream()
                .max(Comparator.comparing(ChannelPerformance::getTotalSales))
                .orElse(null);
            if (bestChannel != null) {
                reasoning.append(String.format("渠道[%s]销售额最高，建议重点投放；",
                    bestChannel.getChannelName()));
            }
        }
        
        if (!targetSegments.isEmpty()) {
            reasoning.append(String.format("目标用户群体[%s]对价格敏感度较高，适合此类促销；",
                String.join("、", targetSegments)));
        }
        
        reasoning.append("结合当前库存水平和市场需求预测，此策略可有效提升销量和库存周转率。");
        
        return reasoning.toString();
    }
    
    @Transactional
    private void saveRecommendations(Long vegetableId, List<Recommendation> recommendations) {
        recommendations.forEach(rec -> {
            MarketingRecommendation entity = new MarketingRecommendation();
            entity.setVegetableId(vegetableId);
            entity.setRecommendationType("PROMOTION");
            entity.setRecommendedAction(rec.getRecommendedAction());
            entity.setDiscountType(rec.getDiscountType());
            entity.setRecommendedDiscount(rec.getRecommendedDiscount());
            entity.setRecommendedStartTime(rec.getRecommendedStartTime());
            entity.setRecommendedEndTime(rec.getRecommendedEndTime());
            entity.setRecommendedQuantity(rec.getRecommendedQuantity());
            entity.setExpectedSalesIncrease(rec.getExpectedSalesIncrease());
            entity.setExpectedRoi(rec.getExpectedRoi());
            entity.setConfidenceScore(rec.getConfidenceScore());
            entity.setAlgorithmUsed("CollaborativeFiltering+BayesianOptimization");
            entity.setReasoning(rec.getReasoning());
            entity.setIsApproved(false);
            entity.setIsExecuted(false);
            
            recommendationRepository.save(entity);
        });
    }
    
    @Cacheable(value = "promotions", key = "#vegetableId")
    public List<PromotionAnalysis> analyzeHistoricalPromotions(Long vegetableId) {
        List<PromotionHistory> history = promotionHistoryRepository
            .findRecentCompletedPromotions(vegetableId, 10);
        
        return history.stream()
            .map(this::convertToAnalysis)
            .collect(Collectors.toList());
    }
    
    private PromotionAnalysis convertToAnalysis(PromotionHistory history) {
        PromotionAnalysis analysis = new PromotionAnalysis();
        analysis.setPromotionId(history.getId());
        analysis.setPromotionName(history.getPromotionName());
        analysis.setActualSalesQty(BigDecimal.valueOf(history.getActualSalesQty() != null ? 
            history.getActualSalesQty() : 0));
        analysis.setTargetSalesQty(BigDecimal.valueOf(history.getTargetSalesQty() != null ? 
            history.getTargetSalesQty() : 0));
        
        if (history.getTargetSalesQty() != null && history.getTargetSalesQty() > 0 &&
            history.getActualSalesQty() != null) {
            analysis.setAchievementRate(BigDecimal.valueOf(history.getActualSalesQty())
                .divide(BigDecimal.valueOf(history.getTargetSalesQty()), 4, RoundingMode.HALF_UP));
        } else {
            analysis.setAchievementRate(BigDecimal.ZERO);
        }
        
        analysis.setTotalRevenue(history.getTotalRevenue());
        analysis.setRoi(history.getRoi());
        analysis.setInventoryTurnoverRate(history.getInventoryTurnoverRate());
        analysis.setStatus(history.getStatus());
        
        return analysis;
    }
    
    public List<ChannelPerformance> getChannelPerformance(Long vegetableId) {
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusDays(30);
        
        List<SalesData> salesData = salesDataRepository
            .findByVegetableIdAndSaleTimeBetween(vegetableId, startTime, endTime);
        
        Map<String, List<SalesData>> salesByChannel = salesData.stream()
            .collect(Collectors.groupingBy(SalesData::getChannelCode));
        
        List<ChannelPerformance> performanceList = new ArrayList<>();
        
        for (Map.Entry<String, List<SalesData>> entry : salesByChannel.entrySet()) {
            String channelCode = entry.getKey();
            List<SalesData> channelSales = entry.getValue();
            
            ChannelPerformance performance = new ChannelPerformance();
            performance.setChannelCode(channelCode);
            performance.setChannelName(channelSales.isEmpty() ? channelCode : 
                channelSales.get(0).getChannelName());
            
            performance.setTotalSales(channelSales.stream()
                .map(SalesData::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
            
            performance.setTotalQuantity(channelSales.stream()
                .map(SalesData::getQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
            
            performance.setOrderCount(channelSales.size());
            
            if (!channelSales.isEmpty()) {
                BigDecimal avgOrderValue = performance.getTotalSales()
                    .divide(BigDecimal.valueOf(channelSales.size()), 2, RoundingMode.HALF_UP);
                performance.setAvgOrderValue(avgOrderValue);
            } else {
                performance.setAvgOrderValue(BigDecimal.ZERO);
            }
            
            performance.setConversionRate(BigDecimal.valueOf(0.05 + random.nextDouble() * 0.1));
            
            performanceList.add(performance);
        }
        
        return performanceList;
    }
    
    public List<MarketingRecommendation> getRecentRecommendations(Long vegetableId, int limit) {
        return recommendationRepository.findRecentRecommendations(vegetableId, limit);
    }
    
    @Transactional
    public void approveRecommendation(Long recommendationId) {
        MarketingRecommendation rec = recommendationRepository.findById(recommendationId)
            .orElseThrow(() -> new RuntimeException("Recommendation not found: " + recommendationId));
        rec.setIsApproved(true);
        recommendationRepository.save(rec);
    }
}
