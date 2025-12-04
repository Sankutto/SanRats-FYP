package com.sanrats.leave.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/leave")
public class LeaveController {
    @GetMapping("/ping")
    public String ping() {
        return "leave-service-alive";
    }
}
