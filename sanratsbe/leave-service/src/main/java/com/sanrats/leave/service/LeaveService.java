package com.sanrats.leave.service;

import com.sanrats.leave.dto.*;
import com.sanrats.leave.entity.Leave;

import java.util.List;

/**
 * Leave Service Interface.
 * 
 * Extension Points:
 * - leave.balance.calculation (REPLACE mode) - calculateBalance()
 * - leave.approval.workflow (REPLACE mode) - processApproval()
 * - leave.eligibility.check (BEFORE mode) - checkEligibility()
 */
public interface LeaveService {

    // ==================== CRUD Operations ====================

    LeaveDTO create(CreateLeaveRequest req);

    LeaveDTO getById(Long id);

    List<LeaveDTO> listAll();

    List<LeaveDTO> getByEmployeeId(Long employeeId);

    LeaveDTO update(Long id, UpdateLeaveRequest req);

    void delete(Long id);

    // ==================== Extension Point Methods ====================

    /**
     * Calculate leave balance for an employee.
     * Extension Point: leave.balance.calculation (REPLACE mode)
     * 
     * Default: Fixed 20 days annual leave
     * Customizable for: Unlimited PTO, tenure-based accrual, etc.
     */
    LeaveBalanceDTO calculateBalance(Long employeeId, String leaveType, Integer year);

    /**
     * Process leave approval.
     * Extension Point: leave.approval.workflow (REPLACE mode)
     * 
     * Default: Single manager approval
     * Customizable for: Multi-level approval, committee approval, etc.
     */
    LeaveApprovalResponse processApproval(LeaveApprovalRequest request);

    /**
     * Check leave eligibility before request.
     * Extension Point: leave.eligibility.check (BEFORE mode)
     * 
     * Default: Check balance available
     * Customizable for: Employment duration check, project deadlines, etc.
     */
    LeaveEligibilityResponse checkEligibility(Long employeeId, String leaveType, int requestedDays);

    // ==================== Balance Management ====================

    List<LeaveBalanceDTO> getBalances(Long employeeId, Integer year);

    LeaveBalanceDTO getBalance(Long employeeId, String leaveType, Integer year);

    void initializeBalances(Long employeeId, Integer year);

    void processYearEndCarryover(Long employeeId, Integer fromYear, Integer toYear);
}