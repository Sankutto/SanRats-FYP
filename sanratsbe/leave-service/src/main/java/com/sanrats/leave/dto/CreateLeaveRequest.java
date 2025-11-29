package com.sanrats.leave.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateLeaveRequest {

    @NotNull
    private Long employeeId;

    @NotNull
    private String leaveType;

    @NotNull
    private String startDate;

    @NotNull
    private String endDate;

    private String reason;

    private String metadata;
}
