package com.sanrats.payroll.controller;

import com.sanrats.payroll.dto.CreatePayrollRequest;
import com.sanrats.payroll.dto.PayrollDTO;
import com.sanrats.payroll.dto.UpdatePayrollRequest;
import com.sanrats.payroll.service.PayrollService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/payroll")
public class PayrollController {

    private final PayrollService service;

    public PayrollController(PayrollService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PayrollDTO> create(@Valid @RequestBody CreatePayrollRequest req) {
        PayrollDTO created = service.create(req);
        return ResponseEntity
                .created(URI.create("/api/payroll/" + created.getId()))
                .body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PayrollDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @GetMapping
    public ResponseEntity<List<PayrollDTO>> listAll() {
        return ResponseEntity.ok(service.listAll());
    }

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<List<PayrollDTO>> getByEmployeeId(@PathVariable Long employeeId) {
        return ResponseEntity.ok(service.getByEmployeeId(employeeId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PayrollDTO> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePayrollRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}