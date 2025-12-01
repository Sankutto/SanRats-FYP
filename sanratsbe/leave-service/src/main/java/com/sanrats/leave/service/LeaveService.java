package com.sanrats.leave.service;

import com.sanrats.leave.dto.CreateLeaveRequest;
import com.sanrats.leave.dto.LeaveDTO;
import com.sanrats.leave.dto.UpdateLeaveRequest;

import java.util.List;

public interface LeaveService {

    LeaveDTO create(CreateLeaveRequest req);

    LeaveDTO getById(Long id);

    List<LeaveDTO> listAll();
    
    List<LeaveDTO> getByEmployeeId(Long employeeId);

    LeaveDTO update(Long id, UpdateLeaveRequest req);

    void delete(Long id);
}