package com.sanrats.leave.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "leave_request")
@Data
public class Leave {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long employeeId;

    private String leaveType;

    private String startDate;

    private String endDate;

    private String status;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String metadata;
}
