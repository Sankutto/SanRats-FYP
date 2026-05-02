"""Pydantic schema for payslip generation."""

from pydantic import BaseModel
from typing import Optional, Dict, Any

from .payroll import SalaryBreakdown, DeductionBreakdown, BonusBreakdown, OvertimeBreakdown


class Payslip(BaseModel):
    """Payslip generated from payroll calculation."""
    employee_id: int
    pay_period: str
    salary: SalaryBreakdown
    deductions: DeductionBreakdown
    bonus: BonusBreakdown
    overtime: OvertimeBreakdown
    gross_pay: float
    net_pay: float
    generated_at: str
    metadata: Optional[Dict[str, Any]] = None
