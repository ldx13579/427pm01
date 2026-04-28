package com.vegetable.prediction.repository;

import com.vegetable.prediction.entity.PredictionResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PredictionResultRepository extends JpaRepository<PredictionResult, Long> {
    
    List<PredictionResult> findByVegetableIdAndPredictionDateAndPredictionType(Long vegetableId, LocalDate predictionDate, String predictionType);
    
    List<PredictionResult> findByVegetableIdAndTargetDateBetween(Long vegetableId, LocalDate startDate, LocalDate endDate);
    
    @Query("SELECT p FROM PredictionResult p WHERE p.vegetableId = :vegetableId AND p.predictionType = :predictionType AND p.predictionDate = (SELECT MAX(p2.predictionDate) FROM PredictionResult p2 WHERE p2.vegetableId = :vegetableId AND p2.predictionType = :predictionType)")
    List<PredictionResult> findLatestPredictions(@Param("vegetableId") Long vegetableId, @Param("predictionType") String predictionType);
    
    @Query("SELECT DISTINCT p.predictionDate FROM PredictionResult p WHERE p.vegetableId = :vegetableId AND p.predictionType = :predictionType ORDER BY p.predictionDate DESC LIMIT :limit")
    List<LocalDate> findRecentPredictionDates(@Param("vegetableId") Long vegetableId, @Param("predictionType") String predictionType, @Param("limit") int limit);
    
    Optional<PredictionResult> findByVegetableIdAndPredictionTypeAndTargetDate(Long vegetableId, String predictionType, LocalDate targetDate);
    
    List<PredictionResult> findByIsVerifiedFalseAndTargetDateBefore(LocalDate date);
}
