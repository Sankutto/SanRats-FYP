"""
SQLAlchemy model for the payroll table.

Matches the existing PostgreSQL payroll table created in init-tenants.sql
for each tenant schema (tenant_001, tenant_002, tenant_003).
"""

from sqlalchemy import Column, BigInteger, String, Date, Numeric, DateTime, func
from sqlalchemy.dialects.postgresql import JSONB

from ..db.database import Base


class Payroll(Base):
    """
    Payroll entity matching the existing database schema.

    Table exists in each tenant schema (tenant_001.payroll, etc.)
    Schema is set dynamically via SET search_path.
    """

    __tablename__ = "payroll"

    id = Column(BigInteger, primary_key=True, autoincrement=True)
    employee_id = Column(BigInteger, nullable=False, index=True)
    pay_period_start = Column(Date, nullable=False)
    pay_period_end = Column(Date, nullable=False)
    base_salary = Column(Numeric(12, 2), nullable=False)
    deductions = Column(Numeric(12, 2), default=0)
    bonuses = Column(Numeric(12, 2), default=0)
    net_pay = Column(Numeric(12, 2), nullable=False)
    status = Column(String(20), default="PENDING")
    paid_at = Column(DateTime, nullable=True)
    metadata_ = Column("metadata", JSONB, default={})
    created_at = Column(DateTime, server_default=func.now())
    updated_at = Column(DateTime, server_default=func.now(), onupdate=func.now())
