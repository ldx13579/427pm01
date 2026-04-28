package com.vegetable.prediction.repository;

import com.vegetable.prediction.entity.Vegetable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface VegetableRepository extends JpaRepository<Vegetable, Long> {
    
    Optional<Vegetable> findByCode(String code);
    
    List<Vegetable> findByIsActiveTrue();
    
    List<Vegetable> findByCategory(String category);
    
    boolean existsByCode(String code);
}
