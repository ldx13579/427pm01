package com.vegetable.prediction.repository;

import com.vegetable.prediction.entity.SalesData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SalesDataRepository extends JpaRepository<SalesData, Long> {
    
    List<SalesData> findByVegetableIdAndSaleTimeBetween(Long vegetableId, LocalDateTime startTime, LocalDateTime endTime);
    
    @Query("SELECT s FROM SalesData s WHERE s.vegetableId = :vegetableId AND s.saleTime >= :startTime ORDER BY s.saleTime DESC")
    List<SalesData> findRecentSales(@Param("vegetableId") Long vegetableId, @Param("startTime") LocalDateTime startTime);
    
    @Query("SELECT SUM(s.amount) FROM SalesData s WHERE s.vegetableId = :vegetableId AND s.saleTime BETWEEN :startTime AND :endTime")
    java.math.BigDecimal sumAmountByVegetableIdAndTimeRange(@Param("vegetableId") Long vegetableId, @Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);
    
    @Query("SELECT SUM(s.quantity) FROM SalesData s WHERE s.vegetableId = :vegetableId AND s.saleTime BETWEEN :startTime AND :endTime")
    java.math.BigDecimal sumQuantityByVegetableIdAndTimeRange(@Param("vegetableId") Long vegetableId, @Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);
    
    List<SalesData> findByChannelCodeAndSaleTimeBetween(String channelCode, LocalDateTime startTime, LocalDateTime endTime);
    
    List<SalesData> findByRegionCodeAndSaleTimeBetween(String regionCode, LocalDateTime startTime, LocalDateTime endTime);
    
    @Query("SELECT DISTINCT s.vegetableId FROM SalesData s WHERE s.saleTime >= :startTime")
    List<Long> findDistinctVegetableIdsBySaleTimeAfter(@Param("startTime") LocalDateTime startTime);
    
    @Query("SELECT DISTINCT s.vegetableId FROM SalesData s WHERE s.saleTime BETWEEN :startTime AND :endTime")
    List<Long> findDistinctVegetableIdsBySaleTimeBetween(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);
    
    @Query("SELECT s FROM SalesData s WHERE s.vegetableId IN :vegetableIds AND s.saleTime BETWEEN :startTime AND :endTime")
    List<SalesData> findByVegetableIdsAndSaleTimeBetween(@Param("vegetableIds") List<Long> vegetableIds, @Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);
    
    List<SalesData> findByVegetableIdAndRegionCode(Long vegetableId, String regionCode);
    
    @Query("SELECT DISTINCT s.regionCode FROM SalesData s WHERE s.vegetableId = :vegetableId")
    List<String> findDistinctRegionCodesByVegetableId(@Param("vegetableId") Long vegetableId);
}
