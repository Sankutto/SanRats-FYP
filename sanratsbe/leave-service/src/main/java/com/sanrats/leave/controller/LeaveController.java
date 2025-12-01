package com.sanrats.leave.controller;

import com.sanrats.leave.dto.CreateLeaveRequest;
import com.sanrats.leave.dto.LeaveDTO;
import com.sanrats.leave.dto.UpdateLeaveRequest;
import com.sanrats.leave.service.LeaveService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/leaves")
public class LeaveController {

    private final LeaveService service;

    public LeaveController(LeaveService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<LeaveDTO> create(@Valid @RequestBody CreateLeaveRequest req) {
        LeaveDTO created = service.create(req);
        return ResponseEntity
                .created(URI.create("/api/leaves/" + created.getId()))
                .body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<LeaveDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @GetMapping
    public ResponseEntity<List<LeaveDTO>> listAll() {
        return ResponseEntity.ok(service.listAll());
    }

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<List<LeaveDTO>> getByEmployeeId(@PathVariable Long employeeId) {
        return ResponseEntity.ok(service.getByEmployeeId(employeeId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LeaveDTO> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateLeaveRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}