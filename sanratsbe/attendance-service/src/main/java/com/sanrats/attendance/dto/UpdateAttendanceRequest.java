package com.sanrats.attendance.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class UpdateAttendanceRequest {

    private LocalDateTime clockIn;
    private LocalDateTime clockOut;
    private String metadata;
}
