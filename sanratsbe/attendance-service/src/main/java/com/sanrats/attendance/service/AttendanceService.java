package com.sanrats.attendance.service;

import com.sanrats.attendance.dto.AttendanceDTO;
import com.sanrats.attendance.dto.CreateAttendanceRequest;
import com.sanrats.attendance.dto.UpdateAttendanceRequest;

import java.util.List;

public interface AttendanceService {

    AttendanceDTO create(CreateAttendanceRequest req);

    AttendanceDTO getById(Long id);

    List<AttendanceDTO> listAll();
    
    List<AttendanceDTO> getByEmployeeId(Long employeeId);

    AttendanceDTO update(Long id, UpdateAttendanceRequest req);

    void delete(Long id);
}