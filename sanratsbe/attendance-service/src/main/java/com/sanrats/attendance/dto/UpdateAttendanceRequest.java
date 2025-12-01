package com.sanrats.attendance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateAttendanceRequest {

    private LocalDate date;
    
    private LocalDateTime checkInTime;
    
    private LocalDateTime checkOutTime;

    private String status; // PRESENT, ABSENT, LATE, HALF_DAY, ON_LEAVE

    private String notes;

    private Map<String, Object> metadata;
}