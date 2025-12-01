package com.sanrats.leave.repository;

import com.sanrats.leave.entity.Leave;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LeaveRepository extends JpaRepository<Leave, Long> {
    
    List<Leave> findByEmployeeId(Long employeeId);
    
    List<Leave> findByEmployeeIdAndStatus(Long employeeId, String status);
    
    List<Leave> findByStatus(String status);
}