package com.sanrats.employee.service;

import com.sanrats.employee.dto.CreateEmployeeRequest;
import com.sanrats.employee.dto.EmployeeDTO;
import com.sanrats.employee.dto.UpdateEmployeeRequest;
import com.sanrats.employee.entity.Employee;
import com.sanrats.employee.exception.ResourceNotFoundException;
import com.sanrats.employee.repository.EmployeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeRepository repo;

    public EmployeeServiceImpl(EmployeeRepository repo) {
        this.repo = repo;
    }

    @Override
    public EmployeeDTO create(CreateEmployeeRequest req) {
        Employee employee = new Employee();
        employee.setFullName(req.getFullName());
        employee.setEmail(req.getEmail());
        employee.setDepartment(req.getDepartment());
        employee.setMetadata(req.getMetadata());

        Employee saved = repo.save(employee);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeDTO getById(Long id) {
        Employee employee = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
        return toDto(employee);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmployeeDTO> listAll() {
        return repo.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public EmployeeDTO update(Long id, UpdateEmployeeRequest req) {
        Employee employee = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));

        if (req.getFullName() != null) {
            employee.setFullName(req.getFullName());
        }
        if (req.getEmail() != null) {
            employee.setEmail(req.getEmail());
        }
        if (req.getDepartment() != null) {
            employee.setDepartment(req.getDepartment());
        }
        if (req.getMetadata() != null) {
            employee.setMetadata(req.getMetadata());
        }

        Employee saved = repo.save(employee);
        return toDto(saved);
    }

    @Override
    public void delete(Long id) {
        Employee employee = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
        repo.delete(employee);
    }

    private EmployeeDTO toDto(Employee entity) {
        return EmployeeDTO.builder()
                .id(entity.getId())
                .fullName(entity.getFullName())
                .email(entity.getEmail())
                .department(entity.getDepartment())
                .metadata(entity.getMetadata())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}