package com.sanrats.employee.dto;

import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEmployeeRequest {

    private String fullName;

    @Email(message = "Invalid email format")
    private String email;

    private String department;

    private Map<String, Object> metadata;
}