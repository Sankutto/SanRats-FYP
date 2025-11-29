package com.sanrats.attendance.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "attendance")
@Data
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long employeeId;

    private LocalDateTime clockIn;

    private LocalDateTime clockOut;

    private Double totalHours; // system-calculated

    @Column(columnDefinition = "TEXT")
    private String metadata; // for extensions (JSON)
}
