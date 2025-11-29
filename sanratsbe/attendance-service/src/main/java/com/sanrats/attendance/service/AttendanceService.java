package com.sanrats.attendance.service;

import com.sanrats.attendance.dto.*;

import java.util.List;

public interface AttendanceService {

    AttendanceDTO create(CreateAttendanceRequest req);

    AttendanceDTO get(Long id);

    List<AttendanceDTO> list();

    AttendanceDTO update(Long id, UpdateAttendanceRequest req);

    void delete(Long id);
}
