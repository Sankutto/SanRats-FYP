package com.sanrats.payroll.repository;

import com.sanrats.payroll.entity.Payroll;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface PayrollRepository extends JpaRepository<Payroll, Long> {

    List<Payroll> findByEmployeeId(Long employeeId);

    List<Payroll> findByEmployeeIdAndStatus(Long employeeId, String status);

    List<Payroll> findByStatus(String status);

    List<Payroll> findByPayPeriodStartBetween(LocalDate startDate, LocalDate endDate);

    List<Payroll> findByEmployeeIdAndPayPeriodStartBetween(
            Long employeeId,
            LocalDate startDate,
            LocalDate endDate
    );
}