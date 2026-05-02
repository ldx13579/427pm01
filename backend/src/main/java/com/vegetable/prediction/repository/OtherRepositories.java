package com.vegetable.prediction.repository;

import com.vegetable.prediction.entity.HolidayInfo;
import com.vegetable.prediction.entity.WeatherData;
import com.vegetable.prediction.entity.LogisticsCost;
import com.vegetable.prediction.entity.PromotionHistory;
import com.vegetable.prediction.entity.MarketingRecommendation;
import com.vegetable.prediction.entity.PriceArbitrageAlert;
import com.vegetable.prediction.entity.InventoryLot;
import com.vegetable.prediction.entity.WeatherSensitivity;
import com.vegetable.prediction.entity.SystemConfig;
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

@Repository
public interface PriceArbitrageAlertRepository extends JpaRepository<PriceArbitrageAlert, Long> {
    
    List<PriceArbitrageAlert> findByVegetableId(Long vegetableId);
    
    List<PriceArbitrageAlert> findByIsResolvedFalse();
    
    List<PriceArbitrageAlert> findByAlertDateBetween(LocalDate startDate, LocalDate endDate);
    
    List<PriceArbitrageAlert> findByVegetableIdAndAlertDateBetween(Long vegetableId, LocalDate startDate, LocalDate endDate);
    
    @Query("SELECT p FROM PriceArbitrageAlert p WHERE p.alertDate = :alertDate ORDER BY p.spreadPercent DESC")
    List<PriceArbitrageAlert> findByAlertDate(@Param("alertDate") LocalDate alertDate);
    
    @Query("SELECT p FROM PriceArbitrageAlert p WHERE p.vegetableId = :vegetableId AND p.isResolved = false ORDER BY p.alertDate DESC")
    List<PriceArbitrageAlert> findUnresolvedByVegetableId(@Param("vegetableId") Long vegetableId);
    
    long countByIsResolvedFalse();
    
    long countByAlertDate(LocalDate alertDate);
}

@Repository
public interface WeatherSensitivityRepository extends JpaRepository<WeatherSensitivity, Long> {
    
    List<WeatherSensitivity> findByVegetableId(Long vegetableId);
    
    List<WeatherSensitivity> findByRegionCode(String regionCode);
    
    Optional<WeatherSensitivity> findByVegetableIdAndRegionCode(Long vegetableId, String regionCode);
    
    @Query("SELECT w FROM WeatherSensitivity w WHERE w.vegetableId = :vegetableId ORDER BY w.lastAnalyzedDate DESC LIMIT 1")
    Optional<WeatherSensitivity> findLatestByVegetableId(@Param("vegetableId") Long vegetableId);
    
    @Query("SELECT w FROM WeatherSensitivity w WHERE w.regionCode = :regionCode AND w.confidenceLevel >= :minConfidence")
    List<WeatherSensitivity> findByRegionCodeAndMinConfidence(@Param("regionCode") String regionCode, @Param("minConfidence") java.math.BigDecimal minConfidence);
    
    @Query("SELECT DISTINCT w.regionCode FROM WeatherSensitivity w")
    List<String> findAllDistinctRegionCodes();
    
    @Query("SELECT AVG(w.tempSensitivity) FROM WeatherSensitivity w WHERE w.regionCode = :regionCode")
    java.math.BigDecimal avgTempSensitivityByRegion(@Param("regionCode") String regionCode);
}

@Repository
public interface SystemConfigRepository extends JpaRepository<SystemConfig, Long> {
    
    Optional<SystemConfig> findByConfigKey(String configKey);
    
    List<SystemConfig> findByIsActiveTrue();
    
    List<SystemConfig> findByConfigTypeAndIsActiveTrue(String configType);
    
    @Query("SELECT s FROM SystemConfig s WHERE s.configKey LIKE :prefix% AND s.isActive = true")
    List<SystemConfig> findByConfigKeyPrefix(@Param("prefix") String prefix);
    
    boolean existsByConfigKey(String configKey);
}

@Repository
public interface InventoryLotRepository extends JpaRepository<InventoryLot, Long> {
    
    List<InventoryLot> findByVegetableId(Long vegetableId);
    
    List<InventoryLot> findByVegetableIdAndIsDepletedFalse(Long vegetableId);
    
    List<InventoryLot> findByIsDepletedFalse();
    
    List<InventoryLot> findByIsExpiredFalseAndIsDepletedFalse();
    
    List<InventoryLot> findByExpiryDateBetween(LocalDate startDate, LocalDate endDate);
    
    List<InventoryLot> findByVegetableIdAndExpiryDateBetween(Long vegetableId, LocalDate startDate, LocalDate endDate);
    
    @Query("SELECT i FROM InventoryLot i WHERE i.isExpired = false AND i.isDepleted = false ORDER BY i.expiryDate ASC, i.currentQuantity DESC")
    List<InventoryLot> findAllActiveOrderByExpiry();
    
    @Query("SELECT i FROM InventoryLot i WHERE i.vegetableId = :vegetableId AND i.isExpired = false AND i.isDepleted = false ORDER BY i.expiryDate ASC")
    List<InventoryLot> findActiveByVegetableIdOrderByExpiry(@Param("vegetableId") Long vegetableId);
    
    Optional<InventoryLot> findByLotNumber(String lotNumber);
    
    @Query("SELECT SUM(i.currentQuantity) FROM InventoryLot i WHERE i.vegetableId = :vegetableId AND i.isExpired = false AND i.isDepleted = false")
    java.math.BigDecimal sumCurrentQuantityByVegetableId(@Param("vegetableId") Long vegetableId);
    
    long countByIsExpiredTrueAndIsDepletedFalse();
    
    @Query("SELECT i FROM InventoryLot i WHERE i.remainingDays <= :days AND i.isExpired = false AND i.isDepleted = false ORDER BY i.remainingDays ASC")
    List<InventoryLot> findExpiringSoon(@Param("days") int days);
    
    @Query("SELECT i FROM InventoryLot i WHERE i.isMustClearTonight = true AND i.isExpired = false AND i.isDepleted = false ORDER BY i.remainingHours ASC")
    List<InventoryLot> findMustClearTonight();
    
    @Query("SELECT i FROM InventoryLot i WHERE i.remainingHours <= :hours AND i.isExpired = false AND i.isDepleted = false ORDER BY i.remainingHours ASC")
    List<InventoryLot> findByRemainingHoursLessThanEqualOrderByRemainingHoursAsc(@Param("hours") Long hours);
    
    @Query("SELECT i FROM InventoryLot i WHERE i.isExpired = false AND i.isDepleted = false ORDER BY i.remainingHours ASC")
    List<InventoryLot> findAllActiveOrderByRemainingHours();
    
    @Query("SELECT COUNT(i) FROM InventoryLot i WHERE i.isMustClearTonight = true AND i.isExpired = false AND i.isDepleted = false")
    long countMustClearTonight();
    
    @Query("SELECT COUNT(i) FROM InventoryLot i WHERE i.broadcastTriggered = false AND i.isMustClearTonight = true AND i.isExpired = false AND i.isDepleted = false")
    long countPendingBroadcastTriggers();
    
    List<InventoryLot> findByBroadcastTriggeredFalseAndIsMustClearTonightTrue();
}

@Repository
public interface PriceAdjustmentSuggestionRepository extends JpaRepository<PriceAdjustmentSuggestion, Long> {
    
    List<PriceAdjustmentSuggestion> findByStatusOrderByCreatedAtDesc(String status);
    
    List<PriceAdjustmentSuggestion> findByVegetableIdOrderByCreatedAtDesc(Long vegetableId);
    
    List<PriceAdjustmentSuggestion> findByIsImplementedFalse();
    
    @Query("SELECT p FROM PriceAdjustmentSuggestion p WHERE p.suggestionDate >= :date ORDER BY p.spreadPercent DESC")
    List<PriceAdjustmentSuggestion> findRecentSuggestions(@Param("date") LocalDate date);
    
    @Query("SELECT COUNT(p) FROM PriceAdjustmentSuggestion p WHERE p.status = 'PENDING'")
    long countPendingSuggestions();
    
    List<PriceAdjustmentSuggestion> findBySpreadPercentGreaterThanEqualOrderByCreatedAtDesc(java.math.BigDecimal percent);
}

@Repository
public interface StoreBroadcastScriptRepository extends JpaRepository<StoreBroadcastScript, Long> {
    
    List<StoreBroadcastScript> findByBroadcastStatusOrderByCreatedAtDesc(String status);
    
    List<StoreBroadcastScript> findByVegetableIdOrderByCreatedAtDesc(Long vegetableId);
    
    List<StoreBroadcastScript> findByIsBroadcastedFalse();
    
    List<StoreBroadcastScript> findByTriggerDateAndIsBroadcastedFalse(LocalDate triggerDate);
    
    @Query("SELECT s FROM StoreBroadcastScript s WHERE s.remainingHours <= :hours AND s.isBroadcasted = false ORDER BY s.remainingHours ASC")
    List<StoreBroadcastScript> findUrgentScripts(@Param("hours") Integer hours);
    
    List<StoreBroadcastScript> findByPriorityLevelOrderByCreatedAtDesc(String priorityLevel);
    
    @Query("SELECT COUNT(s) FROM StoreBroadcastScript s WHERE s.broadcastStatus = 'PENDING'")
    long countPendingBroadcasts();
}

@Repository
public interface ExtremeWeatherAdjustmentRepository extends JpaRepository<ExtremeWeatherAdjustment, Long> {
    
    List<ExtremeWeatherAdjustment> findByStatusOrderByCreatedAtDesc(String status);
    
    List<ExtremeWeatherAdjustment> findByVegetableIdOrderByCreatedAtDesc(Long vegetableId);
    
    List<ExtremeWeatherAdjustment> findByRegionCodeOrderByCreatedAtDesc(String regionCode);
    
    List<ExtremeWeatherAdjustment> findByNotificationSentFalse();
    
    @Query("SELECT e FROM ExtremeWeatherAdjustment e WHERE e.forecastStartDate >= :date ORDER BY e.createdAt DESC")
    List<ExtremeWeatherAdjustment> findUpcomingAdjustments(@Param("date") LocalDate date);
    
    @Query("SELECT COUNT(e) FROM ExtremeWeatherAdjustment e WHERE e.status = 'PENDING'")
    long countPendingAdjustments();
    
    List<ExtremeWeatherAdjustment> findByWeatherEventTypeOrderByCreatedAtDesc(String weatherEventType);
}
