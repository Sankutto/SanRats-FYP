package com.sanrats.leave.controller;

import com.sanrats.leave.dto.*;
import com.sanrats.leave.service.LeaveService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * REST Controller for Leave Management.
 */
@RestController
@RequestMapping("/api/leaves")
@RequiredArgsConstructor
@Slf4j
public class LeaveController {

    private final LeaveService leaveService;

    // ==================== CRUD Endpoints ====================

    @PostMapping
    public ResponseEntity<LeaveDTO> create(@Valid @RequestBody CreateLeaveRequest req) {
        LeaveDTO created = leaveService.create(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<LeaveDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(leaveService.getById(id));
    }

    @GetMapping
    public ResponseEntity<List<LeaveDTO>> listAll() {
        return ResponseEntity.ok(leaveService.listAll());
    }

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<List<LeaveDTO>> getByEmployee(@PathVariable Long employeeId) {
        return ResponseEntity.ok(leaveService.getByEmployeeId(employeeId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LeaveDTO> update(@PathVariable Long id,
            @Valid @RequestBody UpdateLeaveRequest req) {
        return ResponseEntity.ok(leaveService.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        leaveService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ==================== Balance Endpoints ====================

    @GetMapping("/balance/{employeeId}")
    public ResponseEntity<List<LeaveBalanceDTO>> getBalances(
            @PathVariable Long employeeId,
            @RequestParam(required = false) Integer year) {
        int targetYear = year != null ? year : LocalDate.now().getYear();
        return ResponseEntity.ok(leaveService.getBalances(employeeId, targetYear));
    }

    @GetMapping("/balance/{employeeId}/{leaveType}")
    public ResponseEntity<LeaveBalanceDTO> getBalance(
            @PathVariable Long employeeId,
            @PathVariable String leaveType,
            @RequestParam(required = false) Integer year) {
        int targetYear = year != null ? year : LocalDate.now().getYear();
        return ResponseEntity.ok(leaveService.getBalance(employeeId, leaveType, targetYear));
    }

    @PostMapping("/balance/initialize/{employeeId}")
    public ResponseEntity<Map<String, String>> initializeBalances(
            @PathVariable Long employeeId,
            @RequestParam(required = false) Integer year) {
        int targetYear = year != null ? year : LocalDate.now().getYear();
        leaveService.initializeBalances(employeeId, targetYear);
        return ResponseEntity.ok(Map.of(
                "message", "Balances initialized for employee " + employeeId + " for year " + targetYear));
    }

    // ==================== Approval Endpoints ====================

    @PostMapping("/approve")
    public ResponseEntity<LeaveApprovalResponse> processApproval(
            @Valid @RequestBody LeaveApprovalRequest request) {
        return ResponseEntity.ok(leaveService.processApproval(request));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<LeaveApprovalResponse> approve(
            @PathVariable Long id,
            @RequestParam(required = false) Long approverId,
            @RequestParam(required = false) String approverName) {
        LeaveApprovalRequest request = LeaveApprovalRequest.builder()
                .leaveId(id)
                .approved(true)
                .approverId(approverId)
                .approverName(approverName)
                .build();
        return ResponseEntity.ok(leaveService.processApproval(request));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<LeaveApprovalResponse> reject(
            @PathVariable Long id,
            @RequestParam String reason,
            @RequestParam(required = false) Long approverId,
            @RequestParam(required = false) String approverName) {
        LeaveApprovalRequest request = LeaveApprovalRequest.builder()
                .leaveId(id)
                .approved(false)
                .approverId(approverId)
                .approverName(approverName)
                .rejectionReason(reason)
                .build();
        return ResponseEntity.ok(leaveService.processApproval(request));
    }

    // ==================== Eligibility Endpoints ====================

    @GetMapping("/eligibility/{employeeId}/{leaveType}")
    public ResponseEntity<LeaveEligibilityResponse> checkEligibility(
            @PathVariable Long employeeId,
            @PathVariable String leaveType,
            @RequestParam int days) {
        return ResponseEntity.ok(leaveService.checkEligibility(employeeId, leaveType, days));
    }

    // ==================== Carryover Endpoints ====================

    @PostMapping("/carryover/{employeeId}")
    public ResponseEntity<Map<String, String>> processCarryover(
            @PathVariable Long employeeId,
            @RequestParam Integer fromYear,
            @RequestParam Integer toYear) {
        leaveService.processYearEndCarryover(employeeId, fromYear, toYear);
        return ResponseEntity.ok(Map.of(
                "message", "Carryover processed for employee " + employeeId +
                        " from " + fromYear + " to " + toYear));
    }
}