package com.sanrats.employee.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateEmployeeRequest {

    @NotNull
    private Long id;

    private String fullName;

    @Email
    private String email;

    private String department;

    private String metadata;
}
