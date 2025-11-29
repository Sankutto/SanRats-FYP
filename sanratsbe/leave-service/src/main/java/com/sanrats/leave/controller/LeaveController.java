package com.sanrats.leave.controller;

import com.sanrats.leave.dto.*;
import com.sanrats.leave.service.LeaveService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leaves")
public class LeaveController {

    private final LeaveService service;

    public LeaveController(LeaveService service) {
        this.service = service;
    }

    @PostMapping
    public LeaveDTO create(@RequestBody CreateLeaveRequest req) {
        return service.create(req);
    }

    @GetMapping("/{id}")
    public LeaveDTO get(@PathVariable Long id) {
        return service.getById(id);
    }

    @GetMapping
    public List<LeaveDTO> list() {
        return service.listAll();
    }

    @PutMapping
    public LeaveDTO update(@RequestBody UpdateLeaveRequest req) {
        return service.update(req);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
