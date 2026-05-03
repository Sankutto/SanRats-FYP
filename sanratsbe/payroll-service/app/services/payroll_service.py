"""
Payroll business logic with extension point decorators.

This is the core service demonstrating Python @extension_point decorator
as a direct parallel to Java's @ExtensionPoint annotation.

5 Extension Points:
1. payroll.salary.calculation  (REPLACE) - Base salary calculation
2. payroll.deductions.calculate (BEFORE) - Pre-calculate deductions
3. payroll.bonus.calculation   (REPLACE) - Bonus calculation
4. payroll.overtime.rules      (REPLACE) - Overtime calculation
5. payroll.payslip.generate    (AFTER)   - Payslip generation
"""

import logging
from datetime import datetime
from decimal import Decimal
from typing import Optional

from sqlalchemy.ext.asyncio import AsyncSession

import sys
import os
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", ".."))

from tabepm_sdk import extension_point, ExecutionMode, FallbackPolicy

from ..models.payroll import Payroll
from ..repositories.payroll_repository import PayrollRepository
from ..schemas.payroll import (
    PayrollCreate,
    PayrollUpdate,
    PayrollResponse,
    PayrollCalculationResponse,
    SalaryBreakdown,
    DeductionBreakdown,
    BonusBreakdown,
    OvertimeBreakdown,
)
from ..schemas.payslip import Payslip

logger = logging.getLogger(__name__)


class PayrollService:
    """
    Payroll business logic with customizable extension points.

    Each @extension_point decorated method can be intercepted by
    tenant-specific customization services via the TABEPM SDK.
    """

    def __init__(self, session: AsyncSession):
        self.repo = PayrollRepository(session)
        self.session = session

    # =========================================================================
    # CRUD Operations (no extension points - standard operations)
    # =========================================================================

    async def create_payroll(self, request: PayrollCreate) -> Payroll:
        payroll = Payroll(
            employee_id=request.employee_id,
            pay_period_start=request.pay_period_start,
            pay_period_end=request.pay_period_end,
            base_salary=request.base_salary,
            deductions=request.deductions,
            bonuses=request.bonuses,
            net_pay=request.net_pay,
            status=request.status,
            metadata_=request.metadata or {},
        )
        return await self.repo.create(payroll)

    async def get_payroll(self, payroll_id: int) -> Optional[Payroll]:
        return await self.repo.get_by_id(payroll_id)

    async def get_all_payrolls(self):
        return await self.repo.get_all()

    async def get_by_employee(self, employee_id: int):
        return await self.repo.get_by_employee_id(employee_id)

    async def update_payroll(
        self, payroll_id: int, request: PayrollUpdate
    ) -> Optional[Payroll]:
        payroll = await self.repo.get_by_id(payroll_id)
        if not payroll:
            return None
        if request.base_salary is not None:
            payroll.base_salary = request.base_salary
        if request.deductions is not None:
            payroll.deductions = request.deductions
        if request.bonuses is not None:
            payroll.bonuses = request.bonuses
        if request.net_pay is not None:
            payroll.net_pay = request.net_pay
        if request.status is not None:
            payroll.status = request.status
        if request.metadata is not None:
            payroll.metadata_ = request.metadata
        return await self.repo.update(payroll)

    async def delete_payroll(self, payroll_id: int) -> bool:
        return await self.repo.delete_by_id(payroll_id)

    # =========================================================================
    # EXTENSION POINT 1: Salary Calculation (REPLACE)
    # =========================================================================
    @extension_point(
        key="payroll.salary.calculation",
        mode=ExecutionMode.REPLACE,
        fallback_policy=FallbackPolicy.USE_DEFAULT,
        description="Base salary calculation with tenant-specific components",
    )
    async def calculate_salary(
        self, employee_id: int, pay_period: str
    ) -> dict:
        """
        Default salary calculation.

        Customization examples per tenant:
        - TechCorp: Add stock option vesting value
        - HealthCare: Add shift differential (night shift +15%)
        - Manufacturing: Add piece-rate bonuses
        """
        base_salary = await self.repo.get_employee_salary(employee_id)
        if base_salary is None:
            base_salary = Decimal("5000.00")

        salary = float(base_salary)

        return SalaryBreakdown(
            employee_id=employee_id,
            base_salary=salary,
            gross_salary=salary,
            pay_period=pay_period,
            calculation_method="STANDARD",
            metadata={"source": "default_python_implementation"},
        ).model_dump()

    # =========================================================================
    # EXTENSION POINT 2: Deductions Calculation (BEFORE)
    # =========================================================================
    @extension_point(
        key="payroll.deductions.calculate",
        mode=ExecutionMode.BEFORE,
        fallback_policy=FallbackPolicy.USE_DEFAULT,
        description="Pre-calculate tenant-specific deductions",
    )
    async def calculate_deductions(
        self, employee_id: int, gross_salary: float
    ) -> dict:
        """
        Default deductions: Federal tax, state tax, social security, medicare.

        Customization examples per tenant:
        - TechCorp: Add 401k matching (6%), stock purchase plan
        - HealthCare: Add malpractice insurance, professional dues
        - Manufacturing: Add union dues, safety equipment deduction
        """
        federal_tax = gross_salary * 0.22
        state_tax = gross_salary * 0.05
        social_security = gross_salary * 0.062
        medicare = gross_salary * 0.0145
        total = federal_tax + state_tax + social_security + medicare

        return DeductionBreakdown(
            employee_id=employee_id,
            federal_tax=round(federal_tax, 2),
            state_tax=round(state_tax, 2),
            social_security=round(social_security, 2),
            medicare=round(medicare, 2),
            other_deductions={},
            total_deductions=round(total, 2),
            metadata={"source": "default_python_implementation"},
        ).model_dump()

    # =========================================================================
    # EXTENSION POINT 3: Bonus Calculation (REPLACE)
    # =========================================================================
    @extension_point(
        key="payroll.bonus.calculation",
        mode=ExecutionMode.REPLACE,
        fallback_policy=FallbackPolicy.USE_DEFAULT,
        description="Bonus calculation per tenant policy",
    )
    async def calculate_bonus(
        self, employee_id: int, pay_period: str
    ) -> dict:
        """
        Default: No bonus.

        Customization examples per tenant:
        - TechCorp: Quarterly performance bonus + stock grants
        - HealthCare: Patient satisfaction bonus, research publication bonus
        - Manufacturing: Safety record bonus, production efficiency bonus
        """
        return BonusBreakdown(
            employee_id=employee_id,
            performance_bonus=0,
            other_bonuses={},
            total_bonus=0,
            bonus_type="NONE",
            metadata={"source": "default_python_implementation"},
        ).model_dump()

    # =========================================================================
    # EXTENSION POINT 4: Overtime Rules (REPLACE)
    # =========================================================================
    @extension_point(
        key="payroll.overtime.rules",
        mode=ExecutionMode.REPLACE,
        fallback_policy=FallbackPolicy.USE_DEFAULT,
        description="Overtime rules per tenant/industry",
    )
    async def calculate_overtime(
        self, employee_id: int, hours_worked: float, pay_period: str
    ) -> dict:
        """
        Default: Standard 1.5x after 80 hours (bi-weekly).

        Customization examples per tenant:
        - TechCorp: No overtime (exempt salary employees)
        - HealthCare: 1.5x after 8hrs/day, 2x after 12hrs
        - Manufacturing: 1.5x weekdays, 2x weekends, 2.5x holidays
        """
        standard_hours = 80  # Bi-weekly
        overtime_hours = max(0, hours_worked - standard_hours)

        base_salary = await self.repo.get_employee_salary(employee_id)
        if base_salary is None:
            base_salary = Decimal("5000.00")

        # Hourly rate from monthly salary (bi-weekly)
        hourly_rate = float(base_salary) / 80
        overtime_pay = overtime_hours * hourly_rate * 1.5

        return OvertimeBreakdown(
            employee_id=employee_id,
            standard_hours=standard_hours,
            overtime_hours=overtime_hours,
            overtime_rate=1.5,
            overtime_pay=round(overtime_pay, 2),
            calculation_method="STANDARD_1.5X",
            metadata={"source": "default_python_implementation"},
        ).model_dump()

    # =========================================================================
    # EXTENSION POINT 5: Payslip Generation (AFTER)
    # =========================================================================
    @extension_point(
        key="payroll.payslip.generate",
        mode=ExecutionMode.AFTER,
        fallback_policy=FallbackPolicy.USE_DEFAULT,
        description="Payslip generation and formatting",
    )
    async def generate_payslip(
        self, employee_id: int, pay_period: str
    ) -> dict:
        """
        Generate standard payslip combining all calculations.

        AFTER mode: Customization can enhance the generated payslip with:
        - Tenant-specific fields
        - Custom formatting
        - Additional messages or branding
        """
        salary = await self.calculate_salary(employee_id, pay_period)
        gross = salary.get("gross_salary", 0)
        deductions = await self.calculate_deductions(employee_id, gross)
        bonus = await self.calculate_bonus(employee_id, pay_period)
        overtime = await self.calculate_overtime(employee_id, 80, pay_period)

        gross_pay = gross + bonus.get("total_bonus", 0) + overtime.get("overtime_pay", 0)
        net_pay = gross_pay - deductions.get("total_deductions", 0)

        return Payslip(
            employee_id=employee_id,
            pay_period=pay_period,
            salary=SalaryBreakdown(**salary),
            deductions=DeductionBreakdown(**deductions),
            bonus=BonusBreakdown(**bonus),
            overtime=OvertimeBreakdown(**overtime),
            gross_pay=round(gross_pay, 2),
            net_pay=round(net_pay, 2),
            generated_at=datetime.now().isoformat(),
            metadata={"source": "default_python_implementation"},
        ).model_dump()

    # =========================================================================
    # Main Payroll Processing (orchestrates all extension points)
    # =========================================================================
    async def process_payroll(
        self,
        employee_id: int,
        pay_period: str,
        hours_worked: float = 80,
    ) -> PayrollCalculationResponse:
        """
        Process complete payroll for an employee.

        Each sub-call triggers its respective extension point,
        allowing tenant-specific customizations at every step.
        """
        # Each call will trigger extension points if bindings exist
        salary = await self.calculate_salary(employee_id, pay_period)
        gross = salary.get("gross_salary", 0)
        deductions = await self.calculate_deductions(employee_id, gross)
        bonus = await self.calculate_bonus(employee_id, pay_period)
        overtime = await self.calculate_overtime(
            employee_id, hours_worked, pay_period
        )

        gross_pay = gross + bonus.get("total_bonus", 0) + overtime.get("overtime_pay", 0)
        net_pay = gross_pay - deductions.get("total_deductions", 0)

        return PayrollCalculationResponse(
            employee_id=employee_id,
            pay_period=pay_period,
            salary=SalaryBreakdown(**salary),
            deductions=DeductionBreakdown(**deductions),
            bonus=BonusBreakdown(**bonus),
            overtime=OvertimeBreakdown(**overtime),
            gross_pay=round(gross_pay, 2),
            net_pay=round(net_pay, 2),
            metadata={
                "service": "payroll-service-python",
                "sdk": "tabepm-python-sdk",
                "processed_at": datetime.now().isoformat(),
            },
        )
