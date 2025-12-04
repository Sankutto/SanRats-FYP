package com.sanrats.employee.service;

import com.sanrats.employee.dto.CreateEmployeeRequest;
import com.sanrats.employee.dto.EmployeeDTO;
import com.sanrats.employee.dto.UpdateEmployeeRequest;

import java.util.List;

public interface EmployeeService {

    EmployeeDTO create(CreateEmployeeRequest req);

    EmployeeDTO getById(Long id);

    List<EmployeeDTO> listAll();

    EmployeeDTO update(Long id, UpdateEmployeeRequest req);

    void delete(Long id);
}