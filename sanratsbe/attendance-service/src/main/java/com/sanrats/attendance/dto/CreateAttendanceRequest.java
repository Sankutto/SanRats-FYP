package com.sanrats.attendance.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class CreateAttendanceRequest {

    @NotNull
    private Long employeeId;

    private LocalDateTime clockIn;
    private LocalDateTime clockOut;

    private String metadata;
}
