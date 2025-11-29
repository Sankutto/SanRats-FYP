package com.sanrats.employee.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateEmployeeRequest {

    @NotBlank
    private String fullName;

    @Email
    private String email;

    @NotBlank
    private String department;

    private String metadata; // optional — JSON / text
}
