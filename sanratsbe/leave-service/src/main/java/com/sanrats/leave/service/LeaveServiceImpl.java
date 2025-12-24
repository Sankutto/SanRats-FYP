package com.sanrats.leave.service;

import com.sanrats.leave.dto.*;
import com.sanrats.leave.entity.Leave;
import com.sanrats.leave.entity.LeaveBalance;
import com.sanrats.leave.exception.ResourceNotFoundException;
import com.sanrats.leave.exception.ValidationException;
import com.sanrats.leave.repository.LeaveRepository;
import com.sanrats.leave.repository.LeaveBalanceRepository;
import com.sanrats.tabepm.sdk.service.TenantConfigurationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Leave Service Implementation.
 * 
 * Extension Points (to be annotated in Phase 5):
 * - leave.balance.calculation (REPLACE) - calculateBalance()
 * - leave.approval.workflow (REPLACE) - processApproval()
 * - leave.eligibility.check (BEFORE) - checkEligibility()
 */
@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class LeaveServiceImpl implements LeaveService {

    private final LeaveRepository leaveRepo;
    private final LeaveBalanceRepository balanceRepo;
    private final TenantConfigurationService configService;

    // ==================== CRUD Operations ====================

    @Override
    public LeaveDTO create(CreateLeaveRequest req) {
        log.info("Creating leave request for employee: {}", req.getEmployeeId());

        // Check eligibility first
        int requestedDays = calculateDaysCount(req.getStartDate(), req.getEndDate());
        LeaveEligibilityResponse eligibility = checkEligibility(
                req.getEmployeeId(), req.getLeaveType(), requestedDays);

        if (!eligibility.isEligible()) {
            throw new ValidationException("Not eligible for leave: " +
                    String.join(", ", eligibility.getReasons()));
        }

        // Get approval levels from config
        int requiredApprovalLevels = configService.getIntConfig("leave.approval_levels", 1);

        Leave leave = new Leave();
        leave.setEmployeeId(req.getEmployeeId());
        leave.setLeaveType(req.getLeaveType());
        leave.setStartDate(req.getStartDate());
        leave.setEndDate(req.getEndDate());
        leave.setDaysCount(requestedDays);
        leave.setReason(req.getReason());
        leave.setStatus("PENDING");
        leave.setCurrentApprovalLevel(0);
        leave.setRequiredApprovalLevels(requiredApprovalLevels);

        Leave saved = leaveRepo.save(leave);

        // Reserve balance
        LeaveBalance balance = balanceRepo.findByEmployeeIdAndLeaveTypeAndYear(
                req.getEmployeeId(), req.getLeaveType(), req.getStartDate().getYear())
                .orElse(null);
        if (balance != null) {
            balance.reserveDays(requestedDays);
            balanceRepo.save(balance);
        }

        log.info("Leave request created with ID: {}", saved.getId());
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveDTO getById(Long id) {
        Leave leave = leaveRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + id));
        return toDto(leave);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveDTO> listAll() {
        return leaveRepo.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveDTO> getByEmployeeId(Long employeeId) {
        return leaveRepo.findByEmployeeId(employeeId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public LeaveDTO update(Long id, UpdateLeaveRequest req) {
        Leave leave = leaveRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + id));

        if (!"PENDING".equals(leave.getStatus())) {
            throw new ValidationException("Cannot update leave request with status: " + leave.getStatus());
        }

        if (req.getStartDate() != null) {
            leave.setStartDate(req.getStartDate());
        }
        if (req.getEndDate() != null) {
            leave.setEndDate(req.getEndDate());
        }
        if (req.getReason() != null) {
            leave.setReason(req.getReason());
        }

        // Recalculate days
        leave.setDaysCount(calculateDaysCount(leave.getStartDate(), leave.getEndDate()));

        Leave saved = leaveRepo.save(leave);
        return toDto(saved);
    }

    @Override
    public void delete(Long id) {
        Leave leave = leaveRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + id));

        // Release reserved balance if pending
        if ("PENDING".equals(leave.getStatus())) {
            LeaveBalance balance = balanceRepo.findByEmployeeIdAndLeaveTypeAndYear(
                    leave.getEmployeeId(), leave.getLeaveType(), leave.getStartDate().getYear())
                    .orElse(null);
            if (balance != null) {
                balance.releaseDays(leave.getDaysCount());
                balanceRepo.save(balance);
            }
        }

        leaveRepo.delete(leave);
        log.info("Deleted leave request: {}", id);
    }

    // ==================== Extension Point Methods ====================

    /**
     * Calculate leave balance.
     * Extension Point: leave.balance.calculation (REPLACE mode)
     * 
     * Configuration keys:
     * - leave.default_annual_days (default: 20)
     * - leave.default_sick_days (default: 15)
     * - leave.default_personal_days (default: 5)
     * - leave.unlimited_pto (default: false)
     */
    @Override
    public LeaveBalanceDTO calculateBalance(Long employeeId, String leaveType, Integer year) {
        log.debug("Calculating balance for employee {}, type {}, year {}",
                employeeId, leaveType, year);

        // Check if unlimited PTO (for TechCorp-style tenants)
        boolean unlimitedPto = configService.getBoolConfig("leave.unlimited_pto", false);

        // Get or create balance
        LeaveBalance balance = balanceRepo.findByEmployeeIdAndLeaveTypeAndYear(employeeId, leaveType, year)
                .orElse(null);

        if (balance == null) {
            // Create new balance
            int entitledDays;
            if (unlimitedPto && "ANNUAL".equals(leaveType)) {
                entitledDays = 999; // Unlimited
            } else {
                entitledDays = getDefaultEntitlement(leaveType);
            }

            balance = LeaveBalance.builder()
                    .employeeId(employeeId)
                    .leaveType(leaveType)
                    .year(year)
                    .entitledDays(entitledDays)
                    .usedDays(0)
                    .carriedOverDays(0)
                    .pendingDays(0)
                    .build();
            balance = balanceRepo.save(balance);
        }

        return toBalanceDto(balance);
    }

    /**
     * Process leave approval.
     * Extension Point: leave.approval.workflow (REPLACE mode)
     * 
     * Configuration keys:
     * - leave.approval_levels (default: 1)
     * - leave.require_rejection_reason (default: true)
     */
    @Override
    public LeaveApprovalResponse processApproval(LeaveApprovalRequest request) {
        log.info("Processing approval for leave {}: approved={}",
                request.getLeaveId(), request.getApproved());

        Leave leave = leaveRepo.findById(request.getLeaveId())
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + request.getLeaveId()));

        if (!"PENDING".equals(leave.getStatus())) {
            throw new ValidationException("Leave is not pending approval: " + leave.getStatus());
        }

        // Get configuration
        int requiredLevels = configService.getIntConfig("leave.approval_levels", 1);
        boolean requireRejectionReason = configService.getBoolConfig("leave.require_rejection_reason", true);

        String approverName = request.getApproverName() != null
                ? request.getApproverName()
                : "Approver " + request.getApproverId();

        if (request.getApproved()) {
            // Approve
            int currentLevel = leave.getCurrentApprovalLevel() + 1;
            leave.setCurrentApprovalLevel(currentLevel);

            if (currentLevel >= requiredLevels) {
                // Final approval
                leave.setStatus("APPROVED");
                leave.setApprovedBy(request.getApproverId());
                leave.setApprovedByName(approverName);
                leave.setApprovedAt(LocalDateTime.now());

                // Confirm balance usage
                LeaveBalance balance = balanceRepo.findByEmployeeIdAndLeaveTypeAndYear(
                        leave.getEmployeeId(), leave.getLeaveType(), leave.getStartDate().getYear())
                        .orElse(null);
                if (balance != null) {
                    balance.confirmUsage(leave.getDaysCount());
                    balanceRepo.save(balance);
                }

                leaveRepo.save(leave);
                log.info("Leave {} fully approved by {}", leave.getId(), approverName);
                return LeaveApprovalResponse.approved(leave.getId(), approverName);
            } else {
                // Pending next level
                leaveRepo.save(leave);
                log.info("Leave {} approved at level {}, pending level {}",
                        leave.getId(), currentLevel, currentLevel + 1);
                return LeaveApprovalResponse.pendingNextLevel(leave.getId(), currentLevel, requiredLevels);
            }
        } else {
            // Reject
            if (requireRejectionReason &&
                    (request.getRejectionReason() == null || request.getRejectionReason().trim().isEmpty())) {
                throw new ValidationException("Rejection reason is required");
            }

            leave.setStatus("REJECTED");
            leave.setApprovedBy(request.getApproverId());
            leave.setApprovedByName(approverName);
            leave.setRejectionReason(request.getRejectionReason());
            leave.setApprovedAt(LocalDateTime.now());

            // Release reserved balance
            LeaveBalance balance = balanceRepo.findByEmployeeIdAndLeaveTypeAndYear(
                    leave.getEmployeeId(), leave.getLeaveType(), leave.getStartDate().getYear())
                    .orElse(null);
            if (balance != null) {
                balance.releaseDays(leave.getDaysCount());
                balanceRepo.save(balance);
            }

            leaveRepo.save(leave);
            log.info("Leave {} rejected by {}: {}", leave.getId(), approverName, request.getRejectionReason());
            return LeaveApprovalResponse.rejected(leave.getId(), approverName, request.getRejectionReason());
        }
    }

    /**
     * Check leave eligibility.
     * Extension Point: leave.eligibility.check (BEFORE mode)
     * 
     * Configuration keys:
     * - leave.min_employment_days (default: 0)
     * - leave.max_consecutive_days (default: 30)
     * - leave.advance_notice_days (default: 0)
     */
    @Override
    public LeaveEligibilityResponse checkEligibility(Long employeeId, String leaveType, int requestedDays) {
        log.debug("Checking eligibility for employee {}, type {}, days {}",
                employeeId, leaveType, requestedDays);

        // Get configuration
        int maxConsecutiveDays = configService.getIntConfig("leave.max_consecutive_days", 30);

        // Get balance
        int currentYear = LocalDate.now().getYear();
        LeaveBalanceDTO balance = calculateBalance(employeeId, leaveType, currentYear);

        LeaveEligibilityResponse response = LeaveEligibilityResponse.builder()
                .eligible(true)
                .employeeId(employeeId)
                .leaveType(leaveType)
                .requestedDays(requestedDays)
                .availableBalance(balance.getAvailableBalance())
                .entitledDays(balance.getEntitledDays())
                .usedDays(balance.getUsedDays())
                .build();

        // Check 1: Sufficient balance (skip for unlimited PTO)
        boolean unlimitedPto = configService.getBoolConfig("leave.unlimited_pto", false);
        if (!unlimitedPto || !"ANNUAL".equals(leaveType)) {
            if (balance.getAvailableBalance() < requestedDays) {
                response.setEligible(false);
                response.addReason("Insufficient balance. Available: " +
                        balance.getAvailableBalance() + ", Requested: " + requestedDays);
            }
        }

        // Check 2: Max consecutive days
        if (requestedDays > maxConsecutiveDays) {
            response.setEligible(false);
            response.addReason("Exceeds maximum consecutive days allowed: " + maxConsecutiveDays);
        }

        // Add warnings
        if (balance.getAvailableBalance() - requestedDays < 5 && response.isEligible()) {
            response.addWarning("Low balance warning: Only " +
                    (balance.getAvailableBalance() - requestedDays) + " days will remain after this request");
        }

        response.getMetadata().put("tenantId", configService.getCurrentTenantId());
        response.getMetadata().put("checkedAt", LocalDateTime.now().toString());

        return response;
    }

    // ==================== Balance Management ====================

    @Override
    @Transactional(readOnly = true)
    public List<LeaveBalanceDTO> getBalances(Long employeeId, Integer year) {
        return balanceRepo.findByEmployeeIdAndYear(employeeId, year).stream()
                .map(this::toBalanceDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveBalanceDTO getBalance(Long employeeId, String leaveType, Integer year) {
        return calculateBalance(employeeId, leaveType, year);
    }

    @Override
    public void initializeBalances(Long employeeId, Integer year) {
        log.info("Initializing balances for employee {} for year {}", employeeId, year);

        String[] leaveTypes = { "ANNUAL", "SICK", "PERSONAL" };
        for (String leaveType : leaveTypes) {
            calculateBalance(employeeId, leaveType, year);
        }
    }

    @Override
    public void processYearEndCarryover(Long employeeId, Integer fromYear, Integer toYear) {
        log.info("Processing year-end carryover for employee {} from {} to {}",
                employeeId, fromYear, toYear);

        int maxCarryover = configService.getIntConfig("leave.max_carryover_days", 5);
        boolean carryoverEnabled = configService.getBoolConfig("leave.carryover_enabled", true);

        if (!carryoverEnabled) {
            log.info("Carryover disabled for this tenant");
            return;
        }

        List<LeaveBalance> fromBalances = balanceRepo.findByEmployeeIdAndYear(employeeId, fromYear);

        for (LeaveBalance fromBalance : fromBalances) {
            if (!"ANNUAL".equals(fromBalance.getLeaveType())) {
                continue; // Only annual leave carries over
            }

            int available = fromBalance.getAvailableBalance();
            int carryover = Math.min(available, maxCarryover);

            if (carryover > 0) {
                LeaveBalance toBalance = balanceRepo.findByEmployeeIdAndLeaveTypeAndYear(
                        employeeId, fromBalance.getLeaveType(), toYear)
                        .orElse(LeaveBalance.builder()
                                .employeeId(employeeId)
                                .leaveType(fromBalance.getLeaveType())
                                .year(toYear)
                                .entitledDays(getDefaultEntitlement(fromBalance.getLeaveType()))
                                .build());

                toBalance.setCarriedOverDays(carryover);
                balanceRepo.save(toBalance);

                log.info("Carried over {} days for employee {} from {} to {}",
                        carryover, employeeId, fromYear, toYear);
            }
        }
    }

    // ==================== Helper Methods ====================

    private int getDefaultEntitlement(String leaveType) {
        return switch (leaveType) {
            case "ANNUAL" -> configService.getIntConfig("leave.default_annual_days", 20);
            case "SICK" -> configService.getIntConfig("leave.default_sick_days", 15);
            case "PERSONAL" -> configService.getIntConfig("leave.default_personal_days", 5);
            case "MATERNITY" -> configService.getIntConfig("leave.default_maternity_days", 90);
            default -> configService.getIntConfig("leave.default_days", 10);
        };
    }

    private int calculateDaysCount(LocalDate startDate, LocalDate endDate) {
        return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    private LeaveDTO toDto(Leave entity) {
        return LeaveDTO.builder()
                .id(entity.getId())
                .employeeId(entity.getEmployeeId())
                .leaveType(entity.getLeaveType())
                .startDate(entity.getStartDate())
                .endDate(entity.getEndDate())
                .daysCount(entity.getDaysCount())
                .status(entity.getStatus())
                .reason(entity.getReason())
                .approvedBy(entity.getApprovedBy())
                .approvedByName(entity.getApprovedByName())
                .approvedAt(entity.getApprovedAt())
                .rejectionReason(entity.getRejectionReason())
                .currentApprovalLevel(entity.getCurrentApprovalLevel())
                .requiredApprovalLevels(entity.getRequiredApprovalLevels())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private LeaveBalanceDTO toBalanceDto(LeaveBalance entity) {
        return LeaveBalanceDTO.builder()
                .id(entity.getId())
                .employeeId(entity.getEmployeeId())
                .leaveType(entity.getLeaveType())
                .year(entity.getYear())
                .entitledDays(entity.getEntitledDays())
                .usedDays(entity.getUsedDays())
                .carriedOverDays(entity.getCarriedOverDays())
                .pendingDays(entity.getPendingDays())
                .availableBalance(entity.getAvailableBalance())
                .totalEntitlement(entity.getTotalEntitlement())
                .build();
    }
}