"""
Pydantic schemas for payroll request/response DTOs.

Matches the Java PayrollDTO, CreatePayrollRequest, UpdatePayrollRequest patterns.
"""

from pydantic import BaseModel
from typing import Optional, Dict, Any
from datetime import date, datetime
from decimal import Decimal


# ============================================================================
# CRUD Schemas (match existing Java DTOs)
# ============================================================================

class PayrollCreate(BaseModel):
    """Request schema for creating a payroll record."""
    employee_id: int
    pay_period_start: date
    pay_period_end: date
    base_salary: Decimal
    deductions: Decimal = Decimal("0")
    bonuses: Decimal = Decimal("0")
    net_pay: Decimal
    status: str = "PENDING"
    metadata: Optional[Dict[str, Any]] = None


class PayrollUpdate(BaseModel):
    """Request schema for updating a payroll record."""
    base_salary: Optional[Decimal] = None
    deductions: Optional[Decimal] = None
    bonuses: Optional[Decimal] = None
    net_pay: Optional[Decimal] = None
    status: Optional[str] = None
    metadata: Optional[Dict[str, Any]] = None


class PayrollResponse(BaseModel):
    """Response schema for a payroll record."""
    id: int
    employee_id: int
    pay_period_start: date
    pay_period_end: date
    base_salary: Decimal
    deductions: Decimal
    bonuses: Decimal
    net_pay: Decimal
    status: str
    paid_at: Optional[datetime] = None
    metadata: Optional[Dict[str, Any]] = None
    created_at: Optional[datetime] = None
    updated_at: Optional[datetime] = None

    class Config:
        from_attributes = True


# ============================================================================
# Extension Point Schemas (for payroll calculation with customizations)
# ============================================================================

class SalaryBreakdown(BaseModel):
    """Result of salary calculation extension point."""
    employee_id: int
    base_salary: float
    gross_salary: float
    pay_period: str
    calculation_method: str = "STANDARD"
    components: Optional[Dict[str, float]] = None
    metadata: Optional[Dict[str, Any]] = None


class DeductionBreakdown(BaseModel):
    """Result of deductions calculation extension point."""
    employee_id: int
    federal_tax: float = 0
    state_tax: float = 0
    social_security: float = 0
    medicare: float = 0
    other_deductions: Optional[Dict[str, float]] = None
    total_deductions: float = 0
    metadata: Optional[Dict[str, Any]] = None


class BonusBreakdown(BaseModel):
    """Result of bonus calculation extension point."""
    employee_id: int
    performance_bonus: float = 0
    other_bonuses: Optional[Dict[str, float]] = None
    total_bonus: float = 0
    bonus_type: str = "NONE"
    metadata: Optional[Dict[str, Any]] = None


class OvertimeBreakdown(BaseModel):
    """Result of overtime calculation extension point."""
    employee_id: int
    standard_hours: float = 80
    overtime_hours: float = 0
    overtime_rate: float = 1.5
    overtime_pay: float = 0
    calculation_method: str = "STANDARD_1.5X"
    metadata: Optional[Dict[str, Any]] = None


class PayrollCalculationResponse(BaseModel):
    """Complete payroll calculation response combining all extension points."""
    employee_id: int
    pay_period: str
    salary: SalaryBreakdown
    deductions: DeductionBreakdown
    bonus: BonusBreakdown
    overtime: OvertimeBreakdown
    gross_pay: float
    net_pay: float
    metadata: Optional[Dict[str, Any]] = None
