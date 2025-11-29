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
        Employee e = new Employee();
        e.setFullName(req.getFullName());
        e.setEmail(req.getEmail());
        e.setDepartment(req.getDepartment());
        e.setMetadata(req.getMetadata());
        Employee saved = repo.save(e);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeDTO getById(Long id) {
        Employee e = repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
        return toDto(e);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmployeeDTO> listAll() {
        return repo.findAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public EmployeeDTO update(UpdateEmployeeRequest req) {
        Employee e = repo.findById(req.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + req.getId()));
        if (req.getFullName() != null)
            e.setFullName(req.getFullName());
        if (req.getEmail() != null)
            e.setEmail(req.getEmail());
        if (req.getDepartment() != null)
            e.setDepartment(req.getDepartment());
        if (req.getMetadata() != null)
            e.setMetadata(req.getMetadata());
        Employee saved = repo.save(e);
        return toDto(saved);
    }

    @Override
    public void delete(Long id) {
        Employee e = repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
        repo.delete(e);
    }

    private EmployeeDTO toDto(Employee e) {
        EmployeeDTO dto = new EmployeeDTO();
        dto.setId(e.getId());
        dto.setFullName(e.getFullName());
        dto.setEmail(e.getEmail());
        dto.setDepartment(e.getDepartment());
        dto.setMetadata(e.getMetadata());
        return dto;
    }

}
