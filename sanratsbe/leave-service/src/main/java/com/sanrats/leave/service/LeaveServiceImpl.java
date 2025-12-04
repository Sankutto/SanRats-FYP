package com.sanrats.leave.service;

import com.sanrats.leave.dto.CreateLeaveRequest;
import com.sanrats.leave.dto.LeaveDTO;
import com.sanrats.leave.dto.UpdateLeaveRequest;
import com.sanrats.leave.entity.Leave;
import com.sanrats.leave.exception.ResourceNotFoundException;
import com.sanrats.leave.repository.LeaveRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class LeaveServiceImpl implements LeaveService {

    private final LeaveRepository repo;

    public LeaveServiceImpl(LeaveRepository repo) {
        this.repo = repo;
    }

    @Override
    public LeaveDTO create(CreateLeaveRequest req) {
        Leave leave = new Leave();
        leave.setEmployeeId(req.getEmployeeId());
        leave.setLeaveType(req.getLeaveType());
        leave.setStartDate(req.getStartDate());
        leave.setEndDate(req.getEndDate());
        leave.setDaysCount(calculateDays(req.getStartDate(), req.getEndDate()));
        leave.setStatus("PENDING");
        leave.setReason(req.getReason());
        leave.setMetadata(req.getMetadata());

        Leave saved = repo.save(leave);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveDTO getById(Long id) {
        Leave leave = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + id));
        return toDto(leave);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveDTO> listAll() {
        return repo.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveDTO> getByEmployeeId(Long employeeId) {
        return repo.findByEmployeeId(employeeId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public LeaveDTO update(Long id, UpdateLeaveRequest req) {
        Leave leave = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + id));

        if (req.getLeaveType() != null) {
            leave.setLeaveType(req.getLeaveType());
        }
        if (req.getStartDate() != null) {
            leave.setStartDate(req.getStartDate());
        }
        if (req.getEndDate() != null) {
            leave.setEndDate(req.getEndDate());
        }
        if (req.getStatus() != null) {
            leave.setStatus(req.getStatus());
        }
        if (req.getReason() != null) {
            leave.setReason(req.getReason());
        }
        if (req.getMetadata() != null) {
            leave.setMetadata(req.getMetadata());
        }

        // Recalculate days if dates changed
        leave.setDaysCount(calculateDays(leave.getStartDate(), leave.getEndDate()));

        Leave saved = repo.save(leave);
        return toDto(saved);
    }

    @Override
    public void delete(Long id) {
        Leave leave = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + id));
        repo.delete(leave);
    }

    private Integer calculateDays(java.time.LocalDate startDate, java.time.LocalDate endDate) {
        if (startDate == null || endDate == null) {
            return 0;
        }
        // Add 1 to include both start and end dates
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
                .approvedAt(entity.getApprovedAt())
                .metadata(entity.getMetadata())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}