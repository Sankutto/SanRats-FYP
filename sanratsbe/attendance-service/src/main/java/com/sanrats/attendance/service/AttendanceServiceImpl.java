package com.sanrats.attendance.service;

import com.sanrats.attendance.dto.AttendanceDTO;
import com.sanrats.attendance.dto.CreateAttendanceRequest;
import com.sanrats.attendance.dto.UpdateAttendanceRequest;
import com.sanrats.attendance.entity.Attendance;
import com.sanrats.attendance.exception.ResourceNotFoundException;
import com.sanrats.attendance.repository.AttendanceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class AttendanceServiceImpl implements AttendanceService {

    private final AttendanceRepository repo;

    public AttendanceServiceImpl(AttendanceRepository repo) {
        this.repo = repo;
    }

    @Override
    public AttendanceDTO create(CreateAttendanceRequest req) {
        Attendance attendance = new Attendance();
        attendance.setEmployeeId(req.getEmployeeId());
        attendance.setDate(req.getDate());
        attendance.setCheckInTime(req.getCheckInTime());
        attendance.setCheckOutTime(req.getCheckOutTime());
        attendance.setStatus(req.getStatus() != null ? req.getStatus() : "PRESENT");
        attendance.setNotes(req.getNotes());
        attendance.setMetadata(req.getMetadata());

        Attendance saved = repo.save(attendance);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AttendanceDTO getById(Long id) {
        Attendance attendance = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance not found: " + id));
        return toDto(attendance);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceDTO> listAll() {
        return repo.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceDTO> getByEmployeeId(Long employeeId) {
        return repo.findByEmployeeId(employeeId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public AttendanceDTO update(Long id, UpdateAttendanceRequest req) {
        Attendance attendance = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance not found: " + id));

        if (req.getDate() != null) {
            attendance.setDate(req.getDate());
        }
        if (req.getCheckInTime() != null) {
            attendance.setCheckInTime(req.getCheckInTime());
        }
        if (req.getCheckOutTime() != null) {
            attendance.setCheckOutTime(req.getCheckOutTime());
        }
        if (req.getStatus() != null) {
            attendance.setStatus(req.getStatus());
        }
        if (req.getNotes() != null) {
            attendance.setNotes(req.getNotes());
        }
        if (req.getMetadata() != null) {
            attendance.setMetadata(req.getMetadata());
        }

        Attendance saved = repo.save(attendance);
        return toDto(saved);
    }

    @Override
    public void delete(Long id) {
        Attendance attendance = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance not found: " + id));
        repo.delete(attendance);
    }

    /**
     * Calculate total hours worked between check-in and check-out times.
     */
    private Double calculateHours(LocalDateTime checkIn, LocalDateTime checkOut) {
        if (checkIn == null || checkOut == null) {
            return null;
        }
        return Duration.between(checkIn, checkOut).toMinutes() / 60.0;
    }

    private AttendanceDTO toDto(Attendance entity) {
        return AttendanceDTO.builder()
                .id(entity.getId())
                .employeeId(entity.getEmployeeId())
                .date(entity.getDate())
                .checkInTime(entity.getCheckInTime())
                .checkOutTime(entity.getCheckOutTime())
                .status(entity.getStatus())
                .notes(entity.getNotes())
                .totalHours(calculateHours(entity.getCheckInTime(), entity.getCheckOutTime()))
                .metadata(entity.getMetadata())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}