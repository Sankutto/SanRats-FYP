package com.sanrats.leave.service;

import com.sanrats.leave.dto.*;
import com.sanrats.leave.entity.Leave;
import com.sanrats.leave.exception.ResourceNotFoundException;
import com.sanrats.leave.repository.LeaveRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class LeaveServiceImpl implements LeaveService {

    private final LeaveRepository repo;

    public LeaveServiceImpl(LeaveRepository repo) {
        this.repo = repo;
    }

    @Override
    public LeaveDTO create(CreateLeaveRequest req) {
        Leave l = new Leave();
        l.setEmployeeId(req.getEmployeeId());
        l.setLeaveType(req.getLeaveType());
        l.setStartDate(req.getStartDate());
        l.setEndDate(req.getEndDate());
        l.setStatus("PENDING");
        l.setReason(req.getReason());
        l.setMetadata(req.getMetadata());
        return toDto(repo.save(l));
    }

    @Override
    public LeaveDTO getById(Long id) {
        Leave l = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + id));
        return toDto(l);
    }

    @Override
    public List<LeaveDTO> listAll() {
        return repo.findAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public LeaveDTO update(UpdateLeaveRequest req) {
        Leave l = repo.findById(req.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + req.getId()));

        if (req.getLeaveType() != null)
            l.setLeaveType(req.getLeaveType());
        if (req.getStartDate() != null)
            l.setStartDate(req.getStartDate());
        if (req.getEndDate() != null)
            l.setEndDate(req.getEndDate());
        if (req.getStatus() != null)
            l.setStatus(req.getStatus());
        if (req.getReason() != null)
            l.setReason(req.getReason());
        if (req.getMetadata() != null)
            l.setMetadata(req.getMetadata());

        return toDto(repo.save(l));
    }

    @Override
    public void delete(Long id) {
        Leave l = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave not found: " + id));
        repo.delete(l);
    }

    private LeaveDTO toDto(Leave l) {
        LeaveDTO dto = new LeaveDTO();
        dto.setId(l.getId());
        dto.setEmployeeId(l.getEmployeeId());
        dto.setLeaveType(l.getLeaveType());
        dto.setStartDate(l.getStartDate());
        dto.setEndDate(l.getEndDate());
        dto.setStatus(l.getStatus());
        dto.setReason(l.getReason());
        dto.setMetadata(l.getMetadata());
        return dto;
    }
}
