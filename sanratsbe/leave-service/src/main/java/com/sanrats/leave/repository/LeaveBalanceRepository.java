package com.sanrats.leave.repository;

import com.sanrats.leave.entity.LeaveBalance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for LeaveBalance entity.
 */
@Repository
public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

       /**
        * Find balance for specific employee, type, and year.
        */
       Optional<LeaveBalance> findByEmployeeIdAndLeaveTypeAndYear(
                     Long employeeId, String leaveType, Integer year);

       /**
        * Find all balances for an employee in a year.
        */
       List<LeaveBalance> findByEmployeeIdAndYear(Long employeeId, Integer year);

       /**
        * Find all balances for an employee.
        */
       List<LeaveBalance> findByEmployeeId(Long employeeId);

       /**
        * Check if balance exists.
        */
       boolean existsByEmployeeIdAndLeaveTypeAndYear(Long employeeId, String leaveType, Integer year);

       /**
        * Delete all balances for an employee.
        */
       void deleteByEmployeeId(Long employeeId);

       /**
        * Find balances by leave type and year (for reporting).
        */
       List<LeaveBalance> findByLeaveTypeAndYear(String leaveType, Integer year);

       /**
        * Calculate total available balance for an employee across all types.
        */
       @Query("SELECT SUM(lb.entitledDays + lb.carriedOverDays - lb.usedDays - lb.pendingDays) " +
                     "FROM LeaveBalance lb WHERE lb.employeeId = :employeeId AND lb.year = :year")
       Integer calculateTotalAvailableBalance(@Param("employeeId") Long employeeId, @Param("year") Integer year);

       /**
        * Find employees with low balance.
        */
       @Query("SELECT lb FROM LeaveBalance lb WHERE lb.year = :year " +
                     "AND (lb.entitledDays + lb.carriedOverDays - lb.usedDays - lb.pendingDays) < :threshold")
       List<LeaveBalance> findByYearAndAvailableBalanceLessThan(
                     @Param("year") Integer year, @Param("threshold") Integer threshold);
}