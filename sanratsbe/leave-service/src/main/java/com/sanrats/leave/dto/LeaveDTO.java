package com.sanrats.leave.dto;

import lombok.Data;

@Data
public class LeaveDTO {

    private Long id;
    private Long employeeId;
    private String leaveType;
    private String startDate;
    private String endDate;
    private String status;
    private String reason;
    private String metadata;
}
