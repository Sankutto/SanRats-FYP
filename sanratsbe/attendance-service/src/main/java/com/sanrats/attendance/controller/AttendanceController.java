package com.sanrats.attendance.controller;

import com.sanrats.attendance.dto.*;
import com.sanrats.attendance.service.AttendanceService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceService service;

    public AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @PostMapping
    public AttendanceDTO create(@RequestBody CreateAttendanceRequest req) {
        return service.create(req);
    }

    @GetMapping("/{id}")
    public AttendanceDTO get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping
    public List<AttendanceDTO> list() {
        return service.list();
    }

    @PutMapping("/{id}")
    public AttendanceDTO update(@PathVariable Long id, @RequestBody UpdateAttendanceRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
