package com.vegetable.prediction.controller;

import com.vegetable.prediction.dto.CommonDTO.ApiResponse;
import com.vegetable.prediction.entity.Vegetable;
import com.vegetable.prediction.service.VegetableService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Tag(name = "蔬菜管理", description = "蔬菜品种管理API")
@RestController
@RequestMapping("/api/vegetables")
@RequiredArgsConstructor
public class VegetableController {
    
    private final VegetableService vegetableService;
    
    @Operation(summary = "获取所有活跃蔬菜品种")
    @GetMapping
    public ResponseEntity<ApiResponse<List<Vegetable>>> getAllVegetables() {
        List<Vegetable> vegetables = vegetableService.getAllActiveVegetables();
        return ResponseEntity.ok(ApiResponse.success(vegetables));
    }
    
    @Operation(summary = "根据ID获取蔬菜品种")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Vegetable>> getVegetableById(@PathVariable Long id) {
        return vegetableService.getVegetableById(id)
            .map(veg -> ResponseEntity.ok(ApiResponse.success(veg)))
            .orElse(ResponseEntity.notFound().build());
    }
    
    @Operation(summary = "创建蔬菜品种")
    @PostMapping
    public ResponseEntity<ApiResponse<Vegetable>> createVegetable(@RequestBody Vegetable vegetable) {
        Vegetable created = vegetableService.createVegetable(vegetable);
        return ResponseEntity.ok(ApiResponse.success(created));
    }
    
    @Operation(summary = "更新蔬菜品种")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<Vegetable>> updateVegetable(
            @PathVariable Long id, @RequestBody Vegetable vegetable) {
        Vegetable updated = vegetableService.updateVegetable(id, vegetable);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }
    
    @Operation(summary = "删除蔬菜品种（软删除）")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteVegetable(@PathVariable Long id) {
        vegetableService.deleteVegetable(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
    
    @Operation(summary = "根据分类获取蔬菜品种")
    @GetMapping("/category/{category}")
    public ResponseEntity<ApiResponse<List<Vegetable>>> getVegetablesByCategory(@PathVariable String category) {
        List<Vegetable> vegetables = vegetableService.getVegetablesByCategory(category);
        return ResponseEntity.ok(ApiResponse.success(vegetables));
    }
}
