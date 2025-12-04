package com.sanrats.attendance.controller;

import com.sanrats.attendance.dto.AttendanceDTO;
import com.sanrats.attendance.dto.CreateAttendanceRequest;
import com.sanrats.attendance.dto.UpdateAttendanceRequest;
import com.sanrats.attendance.service.AttendanceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceService service;

    public AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AttendanceDTO> create(@Valid @RequestBody CreateAttendanceRequest req) {
        AttendanceDTO created = service.create(req);
        return ResponseEntity
                .created(URI.create("/api/attendance/" + created.getId()))
                .body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AttendanceDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @GetMapping
    public ResponseEntity<List<AttendanceDTO>> listAll() {
        return ResponseEntity.ok(service.listAll());
    }

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<List<AttendanceDTO>> getByEmployeeId(@PathVariable Long employeeId) {
        return ResponseEntity.ok(service.getByEmployeeId(employeeId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AttendanceDTO> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAttendanceRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}