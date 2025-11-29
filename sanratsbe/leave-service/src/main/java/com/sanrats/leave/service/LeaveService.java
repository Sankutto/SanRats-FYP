package com.sanrats.leave.service;

import com.sanrats.leave.dto.*;
import java.util.List;

public interface LeaveService {

    LeaveDTO create(CreateLeaveRequest req);

    LeaveDTO getById(Long id);

    List<LeaveDTO> listAll();

    LeaveDTO update(UpdateLeaveRequest req);

    void delete(Long id);
}
