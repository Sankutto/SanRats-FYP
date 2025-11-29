package com.sanrats.attendance.service;

import com.sanrats.attendance.dto.*;
import com.sanrats.attendance.entity.Attendance;
import com.sanrats.attendance.exception.ResourceNotFoundException;
import com.sanrats.attendance.repository.AttendanceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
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
        Attendance att = new Attendance();

        att.setEmployeeId(req.getEmployeeId());
        att.setClockIn(req.getClockIn());
        att.setClockOut(req.getClockOut());
        att.setMetadata(req.getMetadata());

        att.setTotalHours(calcHours(req.getClockIn(), req.getClockOut()));

        return toDTO(repo.save(att));
    }

    @Override
    @Transactional(readOnly = true)
    public AttendanceDTO get(Long id) {
        Attendance att = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance Not Found: " + id));
        return toDTO(att);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceDTO> list() {
        return repo.findAll().stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Override
    public AttendanceDTO update(Long id, UpdateAttendanceRequest req) {
        Attendance att = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance Not Found: " + id));

        if (req.getClockIn() != null)
            att.setClockIn(req.getClockIn());
        if (req.getClockOut() != null)
            att.setClockOut(req.getClockOut());
        if (req.getMetadata() != null)
            att.setMetadata(req.getMetadata());

        att.setTotalHours(calcHours(att.getClockIn(), att.getClockOut()));

        return toDTO(repo.save(att));
    }

    @Override
    public void delete(Long id) {
        Attendance att = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance Not Found: " + id));

        repo.delete(att);
    }

    private Double calcHours(java.time.LocalDateTime in, java.time.LocalDateTime out) {
        if (in == null || out == null)
            return null;
        return Duration.between(in, out).toMinutes() / 60.0;
    }

    private AttendanceDTO toDTO(Attendance a) {
        return new AttendanceDTO(
                a.getId(),
                a.getEmployeeId(),
                a.getClockIn(),
                a.getClockOut(),
                a.getTotalHours(),
                a.getMetadata());
    }
}
