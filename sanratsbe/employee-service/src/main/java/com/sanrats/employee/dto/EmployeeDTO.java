package com.sanrats.employee.dto;

import lombok.Data;

@Data
public class EmployeeDTO {

    private Long id;
    private String fullName;
    private String email;
    private String department;
    private String metadata;
}
