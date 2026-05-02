package com.vegetable.prediction.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "store_broadcast_scripts")
public class StoreBroadcastScript {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "vegetable_id")
    private Long vegetableId;
    
    @Column(name = "vegetable_name")
    private String vegetableName;
    
    @Column(name = "lot_number")
    private String lotNumber;
    
    @Column(name = "remaining_hours")
    private Integer remainingHours;
    
    @Column(name = "script_type")
    private String scriptType;
    
    @Column(name = "script_content", columnDefinition = "TEXT")
    private String scriptContent;
    
    @Column(name = "script_template_code")
    private String scriptTemplateCode;
    
    @Column(name = "trigger_reason")
    private String triggerReason;
    
    @Column(name = "priority_level")
    private String priorityLevel;
    
    @Column(name = "suggested_broadcast_times")
    private Integer suggestedBroadcastTimes;
    
    @Column(name = "suggested_broadcast_interval_minutes")
    private Integer suggestedBroadcastIntervalMinutes;
    
    @Column(name = "is_broadcasted")
    private Boolean isBroadcasted = false;
    
    @Column(name = "first_broadcast_at")
    private LocalDateTime firstBroadcastAt;
    
    @Column(name = "last_broadcast_at")
    private LocalDateTime lastBroadcastAt;
    
    @Column(name = "broadcast_count")
    private Integer broadcastCount = 0;
    
    @Column(name = "broadcast_status")
    private String broadcastStatus;
    
    @Column(name = "trigger_date")
    private LocalDate triggerDate;
    
    @Column(name = "expire_at")
    private LocalDateTime expireAt;
    
    @Column(name = "notes")
    private String notes;
    
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (triggerDate == null) {
            triggerDate = LocalDate.now();
        }
        if (broadcastStatus == null) {
            broadcastStatus = "PENDING";
        }
        if (suggestedBroadcastTimes == null) {
            suggestedBroadcastTimes = 6;
        }
        if (suggestedBroadcastIntervalMinutes == null) {
            suggestedBroadcastIntervalMinutes = 30;
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
