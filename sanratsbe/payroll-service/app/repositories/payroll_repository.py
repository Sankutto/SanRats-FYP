"""
Data access layer for payroll operations.

Equivalent to Java's PayrollRepository (Spring Data JPA).
"""

from typing import List, Optional
from datetime import date
from decimal import Decimal

from sqlalchemy import select, delete
from sqlalchemy.ext.asyncio import AsyncSession

from ..models.payroll import Payroll


class PayrollRepository:
    """Async repository for payroll CRUD operations."""

    def __init__(self, session: AsyncSession):
        self.session = session

    async def create(self, payroll: Payroll) -> Payroll:
        self.session.add(payroll)
        await self.session.commit()
        await self.session.refresh(payroll)
        return payroll

    async def get_by_id(self, payroll_id: int) -> Optional[Payroll]:
        result = await self.session.execute(
            select(Payroll).where(Payroll.id == payroll_id)
        )
        return result.scalar_one_or_none()

    async def get_all(self) -> List[Payroll]:
        result = await self.session.execute(select(Payroll))
        return list(result.scalars().all())

    async def get_by_employee_id(self, employee_id: int) -> List[Payroll]:
        result = await self.session.execute(
            select(Payroll).where(Payroll.employee_id == employee_id)
        )
        return list(result.scalars().all())

    async def get_by_employee_and_status(
        self, employee_id: int, status: str
    ) -> List[Payroll]:
        result = await self.session.execute(
            select(Payroll).where(
                Payroll.employee_id == employee_id, Payroll.status == status
            )
        )
        return list(result.scalars().all())

    async def get_by_period(
        self, start_date: date, end_date: date
    ) -> List[Payroll]:
        result = await self.session.execute(
            select(Payroll).where(
                Payroll.pay_period_start >= start_date,
                Payroll.pay_period_end <= end_date,
            )
        )
        return list(result.scalars().all())

    async def update(self, payroll: Payroll) -> Payroll:
        await self.session.commit()
        await self.session.refresh(payroll)
        return payroll

    async def delete_by_id(self, payroll_id: int) -> bool:
        result = await self.session.execute(
            delete(Payroll).where(Payroll.id == payroll_id)
        )
        await self.session.commit()
        return result.rowcount > 0

    async def get_employee_salary(self, employee_id: int) -> Optional[Decimal]:
        """Get the latest base salary for an employee from their most recent payroll."""
        result = await self.session.execute(
            select(Payroll.base_salary)
            .where(Payroll.employee_id == employee_id)
            .order_by(Payroll.pay_period_start.desc())
            .limit(1)
        )
        return result.scalar_one_or_none()
