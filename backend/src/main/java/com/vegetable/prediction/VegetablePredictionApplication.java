package com.vegetable.prediction;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class VegetablePredictionApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(VegetablePredictionApplication.class, args);
    }
}
