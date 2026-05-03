"""
Payroll REST API endpoints.

Matches the existing Java PayrollController API paths:
- POST   /api/payroll
- GET    /api/payroll/{id}
- GET    /api/payroll
- GET    /api/payroll/employee/{employeeId}
- PUT    /api/payroll/{id}
- DELETE /api/payroll/{id}

Plus new calculation endpoints:
- GET    /api/payroll/calculate/{employeeId}
- GET    /api/payroll/payslip/{employeeId}
"""

from fastapi import APIRouter, Depends, HTTPException, Header, Query
from typing import Optional, List

from ...schemas.payroll import (
    PayrollCreate,
    PayrollUpdate,
    PayrollResponse,
    PayrollCalculationResponse,
)
from ...schemas.payslip import Payslip
from ...services.payroll_service import PayrollService
from ..dependencies import get_payroll_service

router = APIRouter(prefix="/api/payroll", tags=["Payroll"])


# ============================================================================
# CRUD Endpoints (match existing Java API)
# ============================================================================

@router.post("", response_model=PayrollResponse, status_code=201)
async def create_payroll(
    request: PayrollCreate,
    service: PayrollService = Depends(get_payroll_service),
):
    """Create a new payroll record."""
    payroll = await service.create_payroll(request)
    return _to_response(payroll)


@router.get("/{payroll_id}", response_model=PayrollResponse)
async def get_payroll(
    payroll_id: int,
    service: PayrollService = Depends(get_payroll_service),
):
    """Get payroll by ID."""
    payroll = await service.get_payroll(payroll_id)
    if not payroll:
        raise HTTPException(status_code=404, detail="Payroll not found")
    return _to_response(payroll)


@router.get("", response_model=List[PayrollResponse])
async def list_payrolls(
    service: PayrollService = Depends(get_payroll_service),
):
    """List all payroll records."""
    payrolls = await service.get_all_payrolls()
    return [_to_response(p) for p in payrolls]


@router.get("/employee/{employee_id}", response_model=List[PayrollResponse])
async def get_by_employee(
    employee_id: int,
    service: PayrollService = Depends(get_payroll_service),
):
    """Get payroll records by employee ID."""
    payrolls = await service.get_by_employee(employee_id)
    return [_to_response(p) for p in payrolls]


@router.put("/{payroll_id}", response_model=PayrollResponse)
async def update_payroll(
    payroll_id: int,
    request: PayrollUpdate,
    service: PayrollService = Depends(get_payroll_service),
):
    """Update a payroll record."""
    payroll = await service.update_payroll(payroll_id, request)
    if not payroll:
        raise HTTPException(status_code=404, detail="Payroll not found")
    return _to_response(payroll)


@router.delete("/{payroll_id}", status_code=204)
async def delete_payroll(
    payroll_id: int,
    service: PayrollService = Depends(get_payroll_service),
):
    """Delete a payroll record."""
    deleted = await service.delete_payroll(payroll_id)
    if not deleted:
        raise HTTPException(status_code=404, detail="Payroll not found")


# ============================================================================
# Calculation Endpoints (trigger extension points)
# ============================================================================

@router.get("/calculate/{employee_id}", response_model=PayrollCalculationResponse)
async def calculate_payroll(
    employee_id: int,
    pay_period: str = Query(..., description="Pay period (e.g., '2026-01')"),
    hours_worked: float = Query(80, description="Hours worked in pay period"),
    service: PayrollService = Depends(get_payroll_service),
):
    """
    Calculate payroll for an employee.

    This endpoint triggers all 5 extension points:
    1. payroll.salary.calculation (REPLACE)
    2. payroll.deductions.calculate (BEFORE)
    3. payroll.bonus.calculation (REPLACE)
    4. payroll.overtime.rules (REPLACE)

    Results vary by tenant based on customization bindings.

    Headers:
    - X-Tenant-ID: Tenant identifier (e.g., "tenant_001")
    - X-Customization-ID: Customization key (e.g., "techcorp-v2")
    """
    return await service.process_payroll(employee_id, pay_period, hours_worked)


@router.get("/payslip/{employee_id}")
async def get_payslip(
    employee_id: int,
    pay_period: str = Query(..., description="Pay period (e.g., '2026-01')"),
    service: PayrollService = Depends(get_payroll_service),
):
    """
    Generate payslip for an employee.

    Triggers payroll.payslip.generate extension point (AFTER mode),
    allowing tenant customizations to enhance the output.
    """
    return await service.generate_payslip(employee_id, pay_period)


# ============================================================================
# Helper
# ============================================================================

def _to_response(payroll) -> PayrollResponse:
    """Convert SQLAlchemy Payroll model to Pydantic response."""
    return PayrollResponse(
        id=payroll.id,
        employee_id=payroll.employee_id,
        pay_period_start=payroll.pay_period_start,
        pay_period_end=payroll.pay_period_end,
        base_salary=payroll.base_salary,
        deductions=payroll.deductions,
        bonuses=payroll.bonuses,
        net_pay=payroll.net_pay,
        status=payroll.status,
        paid_at=payroll.paid_at,
        metadata=payroll.metadata_,
        created_at=payroll.created_at,
        updated_at=payroll.updated_at,
    )
