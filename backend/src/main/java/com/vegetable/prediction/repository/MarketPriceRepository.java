package com.vegetable.prediction.repository;

import com.vegetable.prediction.entity.MarketPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface MarketPriceRepository extends JpaRepository<MarketPrice, Long> {
    
    List<MarketPrice> findByVegetableIdAndPriceDateBetween(Long vegetableId, LocalDate startDate, LocalDate endDate);
    
    Optional<MarketPrice> findByVegetableIdAndMarketAndPriceDate(Long vegetableId, String market, LocalDate priceDate);
    
    @Query("SELECT DISTINCT m.market FROM MarketPrice m")
    List<String> findAllDistinctMarkets();
    
    @Query("SELECT m FROM MarketPrice m WHERE m.vegetableId = :vegetableId AND m.priceDate <= :endDate ORDER BY m.priceDate DESC LIMIT :limit")
    List<MarketPrice> findRecentPrices(@Param("vegetableId") Long vegetableId, @Param("endDate") LocalDate endDate, @Param("limit") int limit);
    
    @Query("SELECT m FROM MarketPrice m WHERE m.isCleaned = false ORDER BY m.priceDate ASC")
    List<MarketPrice> findUncleanedData();
    
    List<MarketPrice> findByMarketAndPriceDateBetween(String market, LocalDate startDate, LocalDate endDate);
    
    @Query("SELECT DISTINCT m.vegetableId FROM MarketPrice m WHERE m.priceDate >= :startDate")
    List<Long> findDistinctVegetableIdsByPriceDateAfter(@Param("startDate") LocalDate startDate);
    
    @Query("SELECT DISTINCT m.vegetableId FROM MarketPrice m WHERE m.priceDate BETWEEN :startDate AND :endDate")
    List<Long> findDistinctVegetableIdsByPriceDateBetween(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);
}
