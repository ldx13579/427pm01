package com.vegetable.prediction.service;

import com.vegetable.prediction.entity.Vegetable;
import com.vegetable.prediction.repository.VegetableRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class VegetableService {
    
    private final VegetableRepository vegetableRepository;
    
    @Cacheable(value = "vegetables", key = "'all'")
    public List<Vegetable> getAllActiveVegetables() {
        return vegetableRepository.findByIsActiveTrue();
    }
    
    public Optional<Vegetable> getVegetableById(Long id) {
        return vegetableRepository.findById(id);
    }
    
    public Optional<Vegetable> getVegetableByCode(String code) {
        return vegetableRepository.findByCode(code);
    }
    
    @Transactional
    public Vegetable createVegetable(Vegetable vegetable) {
        if (vegetableRepository.existsByCode(vegetable.getCode())) {
            throw new RuntimeException("Vegetable code already exists: " + vegetable.getCode());
        }
        return vegetableRepository.save(vegetable);
    }
    
    @Transactional
    public Vegetable updateVegetable(Long id, Vegetable vegetable) {
        Vegetable existing = vegetableRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Vegetable not found: " + id));
        
        existing.setName(vegetable.getName());
        existing.setCategory(vegetable.getCategory());
        existing.setUnit(vegetable.getUnit());
        existing.setIsActive(vegetable.getIsActive());
        
        return vegetableRepository.save(existing);
    }
    
    @Transactional
    public void deleteVegetable(Long id) {
        Vegetable vegetable = vegetableRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Vegetable not found: " + id));
        vegetable.setIsActive(false);
        vegetableRepository.save(vegetable);
    }
    
    public List<Vegetable> getVegetablesByCategory(String category) {
        return vegetableRepository.findByCategory(category);
    }
}
