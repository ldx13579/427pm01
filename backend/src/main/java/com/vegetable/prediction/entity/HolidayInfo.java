package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "holiday_info")
public class HolidayInfo {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "holiday_date", nullable = false, unique = true)
    private LocalDate holidayDate;
    
    @Column(name = "holiday_name", nullable = false)
    private String holidayName;
    
    @Column(name = "holiday_type")
    private String holidayType;
    
    @Column(name = "is_weekend")
    private Boolean isWeekend;
    
    @Column(name = "is_holiday")
    private Boolean isHoliday;
    
    @Column(name = "is_workday")
    private Boolean isWorkday;
    
    @Column(name = "is_peak_day")
    private Boolean isPeakDay;
    
    @Column(name = "week_num")
    private Integer weekNum;
    
    @Column(name = "month_num")
    private Integer monthNum;
    
    @Column(name = "year_num")
    private Integer yearNum;
    
    @Column(name = "day_of_week")
    private Integer dayOfWeek;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
