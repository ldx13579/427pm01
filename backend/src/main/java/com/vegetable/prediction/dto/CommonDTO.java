package com.vegetable.prediction.dto;

import lombok.Data;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class CommonDTO {
    
    @Data
    public static class ApiResponse<T> {
        private boolean success;
        private String message;
        private T data;
        private long timestamp;
        
        public static <T> ApiResponse<T> success(T data) {
            ApiResponse<T> response = new ApiResponse<>();
            response.setSuccess(true);
            response.setData(data);
            response.setTimestamp(System.currentTimeMillis());
            return response;
        }
        
        public static <T> ApiResponse<T> error(String message) {
            ApiResponse<T> response = new ApiResponse<>();
            response.setSuccess(false);
            response.setMessage(message);
            response.setTimestamp(System.currentTimeMillis());
            return response;
        }
    }
    
    @Data
    public static class PageResponse<T> {
        private List<T> items;
        private int page;
        private int size;
        private long total;
        private int totalPages;
    }
    
    @Data
    public static class DateRange {
        private LocalDate startDate;
        private LocalDate endDate;
    }
    
    @Data
    public static class KeyValue {
        private String key;
        private String value;
        private Object data;
    }
}
