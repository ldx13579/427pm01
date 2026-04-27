package com.vegetable.prediction.repository;

import com.vegetable.prediction.entity.HolidayInfo;
import com.vegetable.prediction.entity.WeatherData;
import com.vegetable.prediction.entity.LogisticsCost;
import com.vegetable.prediction.entity.PromotionHistory;
import com.vegetable.prediction.entity.MarketingRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface HolidayInfoRepository extends JpaRepository<HolidayInfo, Long> {
    
    Optional<HolidayInfo> findByHolidayDate(LocalDate holidayDate);
    
    List<HolidayInfo> findByHolidayDateBetween(LocalDate startDate, LocalDate endDate);
    
    List<HolidayInfo> findByIsHolidayTrueAndHolidayDateBetween(LocalDate startDate, LocalDate endDate);
}

@Repository
public interface WeatherDataRepository extends JpaRepository<WeatherData, Long> {
    
    Optional<WeatherData> findByRegionCodeAndWeatherDate(String regionCode, LocalDate weatherDate);
    
    List<WeatherData> findByRegionCodeAndWeatherDateBetween(String regionCode, LocalDate startDate, LocalDate endDate);
    
    @Query("SELECT DISTINCT w.regionCode FROM WeatherData w")
    List<String> findAllRegionCodes();
}

@Repository
public interface LogisticsCostRepository extends JpaRepository<LogisticsCost, Long> {
    
    List<LogisticsCost> findByOriginRegionAndDestRegionAndCostDateBetween(String originRegion, String destRegion, LocalDate startDate, LocalDate endDate);
    
    List<LogisticsCost> findByOriginRegionAndCostDateBetween(String originRegion, LocalDate startDate, LocalDate endDate);
}

@Repository
public interface PromotionHistoryRepository extends JpaRepository<PromotionHistory, Long> {
    
    List<PromotionHistory> findByVegetableId(Long vegetableId);
    
    List<PromotionHistory> findByChannelCode(String channelCode);
    
    List<PromotionHistory> findByStartTimeBetween(LocalDateTime startTime, LocalDateTime endTime);
    
    @Query("SELECT p FROM PromotionHistory p WHERE p.vegetableId = :vegetableId AND p.status = 'COMPLETED' ORDER BY p.startTime DESC LIMIT :limit")
    List<PromotionHistory> findRecentCompletedPromotions(@Param("vegetableId") Long vegetableId, @Param("limit") int limit);
}

@Repository
public interface MarketingRecommendationRepository extends JpaRepository<MarketingRecommendation, Long> {
    
    List<MarketingRecommendation> findByVegetableId(Long vegetableId);
    
    List<MarketingRecommendation> findByVegetableIdAndIsExecutedFalse(Long vegetableId);
    
    List<MarketingRecommendation> findByIsApprovedFalse();
    
    @Query("SELECT m FROM MarketingRecommendation m WHERE m.vegetableId = :vegetableId ORDER BY m.createdAt DESC LIMIT :limit")
    List<MarketingRecommendation> findRecentRecommendations(@Param("vegetableId") Long vegetableId, @Param("limit") int limit);
}
