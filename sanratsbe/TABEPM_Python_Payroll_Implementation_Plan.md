# TABEPM Python Implementation Plan: Payroll Service

## Project Overview

**Objective:** Implement the Payroll Service in Python (FastAPI) with a Python TABEPM SDK to demonstrate the language-agnostic nature of the Extension Point-Driven Architecture.

**Why This Matters for Research:**
- Proves SDK architecture is truly language-agnostic (66% portable)
- Shows HTTP/JSON protocol works across languages
- Demonstrates `@decorator` (Python) parallels `@ExtensionPoint` (Java)
- Adds a complete third service demo with different business logic

---

## Architecture Overview

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         PYTHON ECOSYSTEM                                 │
│                                                                          │
│  ┌──────────────────────────┐     ┌──────────────────────────────────┐ │
│  │   Payroll Service        │     │   TABEPM Python SDK              │ │
│  │   (FastAPI)              │     │                                  │ │
│  │                          │     │   • @extension_point decorator   │ │
│  │   Port: 8084             │────▶│   • TabepmClient (HTTP)          │ │
│  │                          │     │   • BindingCache (in-memory)     │ │
│  │   @extension_point(...)  │     │   • CustomizationInvoker         │ │
│  │   def calculate_salary() │     │                                  │ │
│  └──────────────────────────┘     └──────────────────────────────────┘ │
│                                              │                          │
└──────────────────────────────────────────────┼──────────────────────────┘
                                               │
                          HTTP/JSON Protocol   │
                                               ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                         EXISTING JAVA ECOSYSTEM                          │
│                                                                          │
│  ┌──────────────────────────┐     ┌──────────────────────────────────┐ │
│  │   TABEPM Service         │     │   Customization Services         │ │
│  │   (Spring Boot)          │     │                                  │ │
│  │   Port: 8085             │     │   • TechCorp (8091)              │ │
│  │                          │     │   • HealthCare (8092)            │ │
│  │   /api/v1/session/...    │     │   • Manufacturing (8093)         │ │
│  └──────────────────────────┘     └──────────────────────────────────┘ │
│                                                                          │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## Project Structure

```
payroll-service-python/
├── README.md
├── requirements.txt
├── pyproject.toml
├── Dockerfile
├── docker-compose.yml
│
├── tabepm_sdk/                      # Python SDK (reusable library)
│   ├── __init__.py
│   ├── decorator.py                 # @extension_point decorator
│   ├── client.py                    # TabepmClient - HTTP client to TABEPM
│   ├── invoker.py                   # CustomizationInvoker - calls customizations
│   ├── cache.py                     # BindingCache - local caching
│   ├── models.py                    # DTOs: BindingInfo, SessionData, etc.
│   ├── context.py                   # RequestContext - holds X-Customization-ID
│   ├── exceptions.py                # Custom exceptions
│   └── config.py                    # SDK configuration
│
├── app/                             # Payroll Service
│   ├── __init__.py
│   ├── main.py                      # FastAPI app entry point
│   ├── config.py                    # App configuration
│   │
│   ├── api/                         # API Layer
│   │   ├── __init__.py
│   │   ├── routes/
│   │   │   ├── __init__.py
│   │   │   ├── payroll.py           # Payroll endpoints
│   │   │   ├── payslip.py           # Payslip endpoints
│   │   │   └── health.py            # Health check
│   │   └── dependencies.py          # FastAPI dependencies
│   │
│   ├── models/                      # Database Models
│   │   ├── __init__.py
│   │   ├── payroll.py               # Payroll, PayrollItem models
│   │   ├── employee.py              # Employee model (reference)
│   │   └── payslip.py               # Payslip model
│   │
│   ├── schemas/                     # Pydantic Schemas (DTOs)
│   │   ├── __init__.py
│   │   ├── payroll.py               # PayrollCreate, PayrollResponse
│   │   ├── salary.py                # SalaryCalculation schemas
│   │   └── payslip.py               # Payslip schemas
│   │
│   ├── services/                    # Business Logic Layer
│   │   ├── __init__.py
│   │   ├── payroll_service.py       # Core payroll logic with @extension_point
│   │   ├── salary_service.py        # Salary calculations
│   │   ├── deduction_service.py     # Tax & deductions
│   │   └── payslip_service.py       # Payslip generation
│   │
│   ├── repositories/                # Data Access Layer
│   │   ├── __init__.py
│   │   ├── payroll_repository.py
│   │   └── payslip_repository.py
│   │
│   ├── middleware/                  # Middleware
│   │   ├── __init__.py
│   │   ├── tenant_middleware.py     # Extract X-Tenant-ID, X-Customization-ID
│   │   └── logging_middleware.py
│   │
│   └── db/                          # Database
│       ├── __init__.py
│       ├── database.py              # SQLAlchemy setup
│       └── migrations/              # Alembic migrations
│
├── customizations/                  # Tenant Customization Services (Optional - can reuse Java ones)
│   ├── techcorp/
│   │   ├── __init__.py
│   │   ├── main.py                  # FastAPI app for TechCorp payroll customizations
│   │   └── handlers.py
│   ├── healthcare/
│   │   └── ...
│   └── manufacturing/
│       └── ...
│
└── tests/
    ├── __init__.py
    ├── test_sdk/
    │   ├── test_decorator.py
    │   ├── test_client.py
    │   └── test_invoker.py
    ├── test_services/
    │   ├── test_payroll_service.py
    │   └── test_salary_service.py
    └── test_api/
        └── test_payroll_routes.py
```

---

## Phase 1: Python TABEPM SDK (3-4 days)

### 1.1 SDK Models (`tabepm_sdk/models.py`)

```python
from pydantic import BaseModel
from typing import Optional, Dict, Any, List
from enum import Enum

class ExecutionMode(str, Enum):
    BEFORE = "BEFORE"
    AFTER = "AFTER"
    REPLACE = "REPLACE"

class FallbackPolicy(str, Enum):
    USE_DEFAULT = "USE_DEFAULT"
    FAIL = "FAIL"
    SKIP = "SKIP"

class BindingInfo(BaseModel):
    extension_point_key: str
    execution_mode: ExecutionMode
    customization_id: str
    customization_name: str
    customization_endpoint: str
    timeout_ms: int = 5000
    retry_count: int = 1
    fallback_policy: FallbackPolicy = FallbackPolicy.USE_DEFAULT
    priority: int = 0
    healthy: bool = True
    context_template: Optional[Dict[str, Any]] = None

class SessionCustomizations(BaseModel):
    tenant_id: str
    tenant_name: str
    customization_key: str
    bindings: List[BindingInfo]
    configurations: Dict[str, str]
    cached_at: str
    expires_at: str

class CustomizationRequest(BaseModel):
    context: Dict[str, Any]
    payload: Any
    previous_results: Optional[Any] = None

class CustomizationResponse(BaseModel):
    success: bool
    result: Optional[Any] = None
    error: Optional[str] = None
    modified_payload: Optional[Any] = None
```

### 1.2 Request Context (`tabepm_sdk/context.py`)

```python
from contextvars import ContextVar
from typing import Optional

# Context variable to hold request-scoped data
_customization_key: ContextVar[Optional[str]] = ContextVar('customization_key', default=None)
_tenant_id: ContextVar[Optional[str]] = ContextVar('tenant_id', default=None)

class RequestContext:
    @staticmethod
    def set_customization_key(key: str):
        _customization_key.set(key)
    
    @staticmethod
    def get_customization_key() -> Optional[str]:
        return _customization_key.get()
    
    @staticmethod
    def set_tenant_id(tenant_id: str):
        _tenant_id.set(tenant_id)
    
    @staticmethod
    def get_tenant_id() -> Optional[str]:
        return _tenant_id.get()
    
    @staticmethod
    def clear():
        _customization_key.set(None)
        _tenant_id.set(None)
```

### 1.3 TABEPM Client (`tabepm_sdk/client.py`)

```python
import httpx
from typing import Optional
from .models import SessionCustomizations
from .config import SDKConfig

class TabepmClient:
    def __init__(self, config: SDKConfig):
        self.base_url = config.tabepm_url
        self.timeout = config.timeout
        self._client = httpx.AsyncClient(timeout=self.timeout)
    
    async def get_session_customizations(self, customization_key: str) -> Optional[SessionCustomizations]:
        """Fetch all bindings for a customization key from TABEPM service."""
        try:
            response = await self._client.get(
                f"{self.base_url}/api/v1/session/customizations/{customization_key}"
            )
            if response.status_code == 200:
                data = response.json()
                return SessionCustomizations(**data.get('data', data))
            return None
        except Exception as e:
            print(f"Error fetching session customizations: {e}")
            return None
    
    async def close(self):
        await self._client.aclose()
```

### 1.4 Binding Cache (`tabepm_sdk/cache.py`)

```python
from cachetools import TTLCache
from typing import Optional
from .models import SessionCustomizations, BindingInfo

class BindingCache:
    def __init__(self, maxsize: int = 100, ttl: int = 300):  # 5 min TTL
        self._cache: TTLCache = TTLCache(maxsize=maxsize, ttl=ttl)
    
    def get_session(self, customization_key: str) -> Optional[SessionCustomizations]:
        return self._cache.get(customization_key)
    
    def set_session(self, customization_key: str, session: SessionCustomizations):
        self._cache[customization_key] = session
    
    def get_binding(self, customization_key: str, extension_point_key: str) -> Optional[BindingInfo]:
        session = self.get_session(customization_key)
        if session:
            for binding in session.bindings:
                if binding.extension_point_key == extension_point_key:
                    return binding
        return None
    
    def invalidate(self, customization_key: str):
        self._cache.pop(customization_key, None)
    
    def clear(self):
        self._cache.clear()
```

### 1.5 Customization Invoker (`tabepm_sdk/invoker.py`)

```python
import httpx
from typing import Any, Optional
from .models import BindingInfo, CustomizationRequest, CustomizationResponse, ExecutionMode

class CustomizationInvoker:
    def __init__(self):
        self._client = httpx.AsyncClient()
    
    async def invoke(
        self,
        binding: BindingInfo,
        payload: Any,
        context: dict,
        previous_results: Any = None
    ) -> CustomizationResponse:
        """Invoke a customization service."""
        try:
            request = CustomizationRequest(
                context=context,
                payload=payload,
                previous_results=previous_results
            )
            
            response = await self._client.post(
                binding.customization_endpoint,
                json=request.model_dump(),
                timeout=binding.timeout_ms / 1000.0
            )
            
            if response.status_code == 200:
                return CustomizationResponse(**response.json())
            else:
                return CustomizationResponse(
                    success=False,
                    error=f"HTTP {response.status_code}: {response.text}"
                )
        except httpx.TimeoutException:
            return CustomizationResponse(success=False, error="Timeout")
        except Exception as e:
            return CustomizationResponse(success=False, error=str(e))
    
    async def close(self):
        await self._client.aclose()
```

### 1.6 The Decorator (`tabepm_sdk/decorator.py`) ⭐ KEY FILE

```python
import functools
import asyncio
from typing import Callable, Any, Optional
from .models import ExecutionMode, FallbackPolicy, BindingInfo
from .context import RequestContext
from .cache import BindingCache
from .client import TabepmClient
from .invoker import CustomizationInvoker
from .config import SDKConfig

# Global instances (initialized on app startup)
_cache: Optional[BindingCache] = None
_client: Optional[TabepmClient] = None
_invoker: Optional[CustomizationInvoker] = None

def init_sdk(config: SDKConfig):
    """Initialize the SDK. Call this on application startup."""
    global _cache, _client, _invoker
    _cache = BindingCache(maxsize=config.cache_maxsize, ttl=config.cache_ttl)
    _client = TabepmClient(config)
    _invoker = CustomizationInvoker()

def extension_point(
    key: str,
    mode: ExecutionMode = ExecutionMode.BEFORE,
    fallback_policy: FallbackPolicy = FallbackPolicy.USE_DEFAULT,
    timeout: int = 5000
):
    """
    Decorator to mark a method as an extension point.
    
    Usage:
        @extension_point(key="payroll.salary.calculation", mode=ExecutionMode.REPLACE)
        async def calculate_salary(self, employee_id: int) -> SalaryResult:
            # Default implementation
            return SalaryResult(base_salary=5000)
    
    Args:
        key: Unique extension point key (e.g., "payroll.salary.calculation")
        mode: BEFORE, AFTER, or REPLACE
        fallback_policy: What to do if customization fails
        timeout: Timeout in milliseconds
    """
    def decorator(func: Callable) -> Callable:
        @functools.wraps(func)
        async def async_wrapper(*args, **kwargs) -> Any:
            return await _execute_with_extension(
                func, args, kwargs, key, mode, fallback_policy, timeout
            )
        
        @functools.wraps(func)
        def sync_wrapper(*args, **kwargs) -> Any:
            # For sync functions, run in event loop
            return asyncio.get_event_loop().run_until_complete(
                _execute_with_extension(func, args, kwargs, key, mode, fallback_policy, timeout)
            )
        
        # Return appropriate wrapper based on function type
        if asyncio.iscoroutinefunction(func):
            return async_wrapper
        return sync_wrapper
    
    return decorator


async def _execute_with_extension(
    func: Callable,
    args: tuple,
    kwargs: dict,
    key: str,
    mode: ExecutionMode,
    fallback_policy: FallbackPolicy,
    timeout: int
) -> Any:
    """Core extension point execution logic."""
    
    # Get customization key from request context
    customization_key = RequestContext.get_customization_key()
    
    # If no customization key, execute default
    if not customization_key:
        return await _call_function(func, args, kwargs)
    
    # Try to get binding from cache
    binding = _cache.get_binding(customization_key, key)
    
    # If not in cache, fetch from TABEPM
    if binding is None:
        session = await _client.get_session_customizations(customization_key)
        if session:
            _cache.set_session(customization_key, session)
            binding = _cache.get_binding(customization_key, key)
    
    # If no binding, execute default
    if binding is None:
        return await _call_function(func, args, kwargs)
    
    # Build context for customization
    context = {
        "tenant_id": RequestContext.get_tenant_id(),
        "customization_key": customization_key,
        "extension_point_key": key,
        "execution_mode": mode.value
    }
    
    # Get payload from args/kwargs (first arg after self, or kwargs)
    payload = _extract_payload(args, kwargs)
    
    # Execute based on mode
    try:
        if mode == ExecutionMode.BEFORE:
            return await _execute_before(func, args, kwargs, binding, payload, context)
        elif mode == ExecutionMode.AFTER:
            return await _execute_after(func, args, kwargs, binding, payload, context)
        elif mode == ExecutionMode.REPLACE:
            return await _execute_replace(func, args, kwargs, binding, payload, context, fallback_policy)
    except Exception as e:
        return await _handle_fallback(func, args, kwargs, fallback_policy, e)


async def _execute_before(func, args, kwargs, binding, payload, context) -> Any:
    """BEFORE mode: Customization modifies input, then core runs."""
    response = await _invoker.invoke(binding, payload, context)
    
    if response.success and response.modified_payload is not None:
        # Use modified payload
        kwargs = _update_kwargs_with_payload(kwargs, response.modified_payload)
    
    return await _call_function(func, args, kwargs)


async def _execute_after(func, args, kwargs, binding, payload, context) -> Any:
    """AFTER mode: Core runs first, then customization modifies output."""
    result = await _call_function(func, args, kwargs)
    
    response = await _invoker.invoke(binding, payload, context, previous_results=result)
    
    if response.success and response.result is not None:
        return response.result
    
    return result


async def _execute_replace(func, args, kwargs, binding, payload, context, fallback_policy) -> Any:
    """REPLACE mode: Customization completely replaces core logic."""
    response = await _invoker.invoke(binding, payload, context)
    
    if response.success and response.result is not None:
        return response.result
    
    # Fallback to default if customization fails
    if fallback_policy == FallbackPolicy.USE_DEFAULT:
        return await _call_function(func, args, kwargs)
    elif fallback_policy == FallbackPolicy.FAIL:
        raise Exception(f"Customization failed: {response.error}")
    else:  # SKIP
        return None


async def _handle_fallback(func, args, kwargs, fallback_policy, error) -> Any:
    """Handle errors based on fallback policy."""
    if fallback_policy == FallbackPolicy.USE_DEFAULT:
        return await _call_function(func, args, kwargs)
    elif fallback_policy == FallbackPolicy.FAIL:
        raise error
    else:  # SKIP
        return None


async def _call_function(func: Callable, args: tuple, kwargs: dict) -> Any:
    """Call function, handling both sync and async."""
    if asyncio.iscoroutinefunction(func):
        return await func(*args, **kwargs)
    return func(*args, **kwargs)


def _extract_payload(args: tuple, kwargs: dict) -> Any:
    """Extract payload from function arguments."""
    # Skip 'self' if present (args[0] for methods)
    if len(args) > 1:
        return args[1] if not kwargs else {**{"_args": args[1:]}, **kwargs}
    return kwargs


def _update_kwargs_with_payload(kwargs: dict, new_payload: Any) -> dict:
    """Update kwargs with modified payload from customization."""
    if isinstance(new_payload, dict):
        return {**kwargs, **new_payload}
    return kwargs
```

### 1.7 SDK Configuration (`tabepm_sdk/config.py`)

```python
from pydantic import BaseModel

class SDKConfig(BaseModel):
    tabepm_url: str = "http://localhost:8085"
    timeout: float = 10.0
    cache_maxsize: int = 100
    cache_ttl: int = 300  # 5 minutes
    
    class Config:
        env_prefix = "TABEPM_"
```

---

## Phase 2: Payroll Service Core (4-5 days)

### 2.1 Extension Points for Payroll

| Extension Point Key | Mode | Description | Tenant Variations |
|---------------------|------|-------------|-------------------|
| `payroll.salary.calculation` | REPLACE | Base salary calculation | TechCorp: Include stock vesting. HealthCare: Include shift differentials. Manufacturing: Include piece-rate. |
| `payroll.deductions.calculate` | BEFORE | Pre-calculate deductions | TechCorp: 401k matching. HealthCare: Malpractice insurance. Manufacturing: Union dues. |
| `payroll.bonus.calculation` | REPLACE | Bonus calculation | TechCorp: Performance + stock. HealthCare: Patient satisfaction. Manufacturing: Safety bonus. |
| `payroll.overtime.rules` | REPLACE | Overtime calculation | TechCorp: No overtime (salary). HealthCare: 1.5x after 8hrs. Manufacturing: 2x weekends. |
| `payroll.payslip.generate` | AFTER | Payslip generation | Different formats, additional fields per tenant |

### 2.2 Payroll Service Implementation (`app/services/payroll_service.py`)

```python
from typing import Optional
from tabepm_sdk import extension_point, ExecutionMode, FallbackPolicy
from ..schemas.payroll import (
    PayrollCalculationRequest,
    PayrollCalculationResponse,
    SalaryBreakdown,
    DeductionBreakdown,
    BonusBreakdown
)
from ..schemas.payslip import Payslip

class PayrollService:
    
    def __init__(self, employee_repo, payroll_repo):
        self.employee_repo = employee_repo
        self.payroll_repo = payroll_repo
    
    # =========================================================================
    # EXTENSION POINT 1: Salary Calculation (REPLACE)
    # =========================================================================
    @extension_point(
        key="payroll.salary.calculation",
        mode=ExecutionMode.REPLACE,
        fallback_policy=FallbackPolicy.USE_DEFAULT
    )
    async def calculate_salary(
        self, 
        employee_id: int, 
        pay_period: str
    ) -> SalaryBreakdown:
        """
        Default salary calculation.
        
        Customization Examples:
        - TechCorp: Add stock option vesting value
        - HealthCare: Add shift differential (night shift +15%)
        - Manufacturing: Add piece-rate bonuses
        """
        employee = await self.employee_repo.get(employee_id)
        
        base_salary = employee.base_salary
        
        return SalaryBreakdown(
            employee_id=employee_id,
            base_salary=base_salary,
            gross_salary=base_salary,
            pay_period=pay_period,
            calculation_method="STANDARD"
        )
    
    # =========================================================================
    # EXTENSION POINT 2: Deductions Calculation (BEFORE)
    # =========================================================================
    @extension_point(
        key="payroll.deductions.calculate",
        mode=ExecutionMode.BEFORE,
        fallback_policy=FallbackPolicy.USE_DEFAULT
    )
    async def calculate_deductions(
        self,
        employee_id: int,
        gross_salary: float
    ) -> DeductionBreakdown:
        """
        Default deductions: Federal tax, state tax, social security.
        
        Customization Examples:
        - TechCorp: Add 401k matching (6%), stock purchase plan
        - HealthCare: Add malpractice insurance, professional dues
        - Manufacturing: Add union dues, safety equipment deduction
        """
        federal_tax = gross_salary * 0.22  # 22% federal
        state_tax = gross_salary * 0.05    # 5% state
        social_security = gross_salary * 0.062  # 6.2% SS
        medicare = gross_salary * 0.0145   # 1.45% Medicare
        
        total_deductions = federal_tax + state_tax + social_security + medicare
        
        return DeductionBreakdown(
            employee_id=employee_id,
            federal_tax=federal_tax,
            state_tax=state_tax,
            social_security=social_security,
            medicare=medicare,
            other_deductions={},
            total_deductions=total_deductions
        )
    
    # =========================================================================
    # EXTENSION POINT 3: Bonus Calculation (REPLACE)
    # =========================================================================
    @extension_point(
        key="payroll.bonus.calculation",
        mode=ExecutionMode.REPLACE,
        fallback_policy=FallbackPolicy.USE_DEFAULT
    )
    async def calculate_bonus(
        self,
        employee_id: int,
        pay_period: str
    ) -> BonusBreakdown:
        """
        Default: No bonus (or standard annual bonus prorated).
        
        Customization Examples:
        - TechCorp: Quarterly performance bonus + stock grants
        - HealthCare: Patient satisfaction bonus, research publication bonus
        - Manufacturing: Safety record bonus, production efficiency bonus
        """
        return BonusBreakdown(
            employee_id=employee_id,
            performance_bonus=0,
            other_bonuses={},
            total_bonus=0,
            bonus_type="NONE"
        )
    
    # =========================================================================
    # EXTENSION POINT 4: Overtime Rules (REPLACE)
    # =========================================================================
    @extension_point(
        key="payroll.overtime.rules",
        mode=ExecutionMode.REPLACE,
        fallback_policy=FallbackPolicy.USE_DEFAULT
    )
    async def calculate_overtime(
        self,
        employee_id: int,
        hours_worked: float,
        pay_period: str
    ) -> dict:
        """
        Default: Standard 1.5x after 40 hours.
        
        Customization Examples:
        - TechCorp: No overtime (exempt salary employees)
        - HealthCare: 1.5x after 8hrs/day, 2x after 12hrs
        - Manufacturing: 1.5x weekdays, 2x weekends, 2.5x holidays
        """
        standard_hours = 40 * 2  # Bi-weekly
        overtime_hours = max(0, hours_worked - standard_hours)
        
        employee = await self.employee_repo.get(employee_id)
        hourly_rate = employee.base_salary / (40 * 52 / 12) / 2  # Bi-weekly hourly
        
        overtime_pay = overtime_hours * hourly_rate * 1.5
        
        return {
            "employee_id": employee_id,
            "standard_hours": standard_hours,
            "overtime_hours": overtime_hours,
            "overtime_rate": 1.5,
            "overtime_pay": overtime_pay,
            "calculation_method": "STANDARD_1.5X"
        }
    
    # =========================================================================
    # EXTENSION POINT 5: Payslip Generation (AFTER)
    # =========================================================================
    @extension_point(
        key="payroll.payslip.generate",
        mode=ExecutionMode.AFTER,
        fallback_policy=FallbackPolicy.USE_DEFAULT
    )
    async def generate_payslip(
        self,
        employee_id: int,
        pay_period: str
    ) -> Payslip:
        """
        Generate standard payslip.
        
        Customization (AFTER mode) can:
        - Add tenant-specific fields
        - Format differently
        - Add custom messages
        - Include tenant branding
        """
        salary = await self.calculate_salary(employee_id, pay_period)
        deductions = await self.calculate_deductions(employee_id, salary.gross_salary)
        bonus = await self.calculate_bonus(employee_id, pay_period)
        overtime = await self.calculate_overtime(employee_id, 80, pay_period)  # Assume 80 hrs
        
        net_pay = (
            salary.gross_salary 
            + bonus.total_bonus 
            + overtime["overtime_pay"]
            - deductions.total_deductions
        )
        
        return Payslip(
            employee_id=employee_id,
            pay_period=pay_period,
            salary=salary,
            deductions=deductions,
            bonus=bonus,
            overtime=overtime,
            gross_pay=salary.gross_salary + bonus.total_bonus + overtime["overtime_pay"],
            net_pay=net_pay,
            generated_at=datetime.now().isoformat()
        )
    
    # =========================================================================
    # Main Payroll Processing (uses all extension points)
    # =========================================================================
    async def process_payroll(
        self,
        employee_id: int,
        pay_period: str,
        hours_worked: float = 80
    ) -> PayrollCalculationResponse:
        """Process complete payroll for an employee."""
        
        # Each of these calls will trigger extension points
        salary = await self.calculate_salary(employee_id, pay_period)
        deductions = await self.calculate_deductions(employee_id, salary.gross_salary)
        bonus = await self.calculate_bonus(employee_id, pay_period)
        overtime = await self.calculate_overtime(employee_id, hours_worked, pay_period)
        payslip = await self.generate_payslip(employee_id, pay_period)
        
        return PayrollCalculationResponse(
            employee_id=employee_id,
            pay_period=pay_period,
            salary=salary,
            deductions=deductions,
            bonus=bonus,
            overtime=overtime,
            payslip=payslip
        )
```

### 2.3 FastAPI Routes (`app/api/routes/payroll.py`)

```python
from fastapi import APIRouter, Depends, Header
from typing import Optional
from tabepm_sdk import RequestContext
from ...services.payroll_service import PayrollService
from ...schemas.payroll import PayrollCalculationResponse

router = APIRouter(prefix="/api/payroll", tags=["Payroll"])

@router.get("/calculate/{employee_id}")
async def calculate_payroll(
    employee_id: int,
    pay_period: str,
    hours_worked: float = 80,
    x_tenant_id: Optional[str] = Header(None, alias="X-Tenant-ID"),
    x_customization_id: Optional[str] = Header(None, alias="X-Customization-ID"),
    payroll_service: PayrollService = Depends()
) -> PayrollCalculationResponse:
    """
    Calculate payroll for an employee.
    
    Headers:
    - X-Tenant-ID: Tenant identifier
    - X-Customization-ID: Customization key (e.g., "techcorp-v2")
    """
    # Set context for extension points
    if x_customization_id:
        RequestContext.set_customization_key(x_customization_id)
    if x_tenant_id:
        RequestContext.set_tenant_id(x_tenant_id)
    
    try:
        result = await payroll_service.process_payroll(
            employee_id=employee_id,
            pay_period=pay_period,
            hours_worked=hours_worked
        )
        return result
    finally:
        RequestContext.clear()


@router.get("/payslip/{employee_id}")
async def get_payslip(
    employee_id: int,
    pay_period: str,
    x_customization_id: Optional[str] = Header(None, alias="X-Customization-ID"),
    payroll_service: PayrollService = Depends()
):
    """Generate payslip for an employee."""
    if x_customization_id:
        RequestContext.set_customization_key(x_customization_id)
    
    try:
        return await payroll_service.generate_payslip(employee_id, pay_period)
    finally:
        RequestContext.clear()
```

---

## Phase 3: Tenant Customization Endpoints (2-3 days)

### 3.1 Add Payroll Customizations to Existing Java Services

Add new endpoints to existing customization services:

**TechCorp Customization Service (Port 8091):**
```
POST /payroll/calculate-salary      → Stock vesting included
POST /payroll/calculate-bonus       → Performance + equity
POST /payroll/calculate-overtime    → Returns $0 (exempt)
POST /payroll/calculate-deductions  → 401k matching
```

**HealthCare Customization Service (Port 8092):**
```
POST /payroll/calculate-salary      → Shift differentials
POST /payroll/calculate-bonus       → Patient satisfaction
POST /payroll/calculate-overtime    → Complex medical rules
POST /payroll/calculate-deductions  → Malpractice insurance
```

**Manufacturing Customization Service (Port 8093):**
```
POST /payroll/calculate-salary      → Piece-rate included
POST /payroll/calculate-bonus       → Safety bonus
POST /payroll/calculate-overtime    → 2x weekends, 2.5x holidays
POST /payroll/calculate-deductions  → Union dues
```

### 3.2 Register in TABEPM Database

```sql
-- V13: Register Payroll Extension Points
INSERT INTO tabepm.extension_points (extension_point_key, service_name, method_name, layer, execution_mode, description, default_timeout_ms)
VALUES
    ('payroll.salary.calculation', 'payroll-service', 'calculateSalary', 'BUSINESS_LOGIC', 'REPLACE', 'Base salary calculation with tenant-specific components', 5000),
    ('payroll.deductions.calculate', 'payroll-service', 'calculateDeductions', 'BUSINESS_LOGIC', 'BEFORE', 'Pre-calculate tenant-specific deductions', 5000),
    ('payroll.bonus.calculation', 'payroll-service', 'calculateBonus', 'BUSINESS_LOGIC', 'REPLACE', 'Bonus calculation per tenant policy', 5000),
    ('payroll.overtime.rules', 'payroll-service', 'calculateOvertime', 'BUSINESS_LOGIC', 'REPLACE', 'Overtime rules per tenant/industry', 5000),
    ('payroll.payslip.generate', 'payroll-service', 'generatePayslip', 'BUSINESS_LOGIC', 'AFTER', 'Payslip generation and formatting', 5000);

-- V14: Register Payroll Customizations
INSERT INTO tabepm.customizations (customization_id, name, description, service_endpoint, supported_extension_points, owner_tenant_id, status)
VALUES
    ('techcorp-payroll', 'TechCorp Payroll Customization', 'Stock options, performance bonuses', 'http://localhost:8091/payroll', 
     ARRAY['payroll.salary.calculation', 'payroll.bonus.calculation', 'payroll.overtime.rules', 'payroll.deductions.calculate'], 
     'tenant_001', 'ACTIVE'),
    ('healthcare-payroll', 'HealthCare Payroll Customization', 'Shift differentials, medical bonuses', 'http://localhost:8092/payroll',
     ARRAY['payroll.salary.calculation', 'payroll.bonus.calculation', 'payroll.overtime.rules', 'payroll.deductions.calculate'],
     'tenant_002', 'ACTIVE'),
    ('manufacturing-payroll', 'Manufacturing Payroll Customization', 'Piece-rate, safety bonuses, union', 'http://localhost:8093/payroll',
     ARRAY['payroll.salary.calculation', 'payroll.bonus.calculation', 'payroll.overtime.rules', 'payroll.deductions.calculate'],
     'tenant_003', 'ACTIVE');

-- V15: Create Payroll Bindings
INSERT INTO tabepm.extension_bindings (tenant_id, extension_point_key, customization_id, priority, is_active, fallback_policy)
VALUES
    -- TechCorp bindings
    ('tenant_001', 'payroll.salary.calculation', 'techcorp-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_001', 'payroll.bonus.calculation', 'techcorp-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_001', 'payroll.overtime.rules', 'techcorp-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_001', 'payroll.deductions.calculate', 'techcorp-payroll', 1, true, 'USE_DEFAULT'),
    
    -- HealthCare bindings
    ('tenant_002', 'payroll.salary.calculation', 'healthcare-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_002', 'payroll.bonus.calculation', 'healthcare-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_002', 'payroll.overtime.rules', 'healthcare-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_002', 'payroll.deductions.calculate', 'healthcare-payroll', 1, true, 'USE_DEFAULT'),
    
    -- Manufacturing bindings
    ('tenant_003', 'payroll.salary.calculation', 'manufacturing-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_003', 'payroll.bonus.calculation', 'manufacturing-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_003', 'payroll.overtime.rules', 'manufacturing-payroll', 1, true, 'USE_DEFAULT'),
    ('tenant_003', 'payroll.deductions.calculate', 'manufacturing-payroll', 1, true, 'USE_DEFAULT');
```

---

## Phase 4: Testing & Documentation (2-3 days)

### 4.1 Demo Scenarios

| Tenant | GET /api/payroll/calculate/1 | Expected Differences |
|--------|------------------------------|----------------------|
| **TechCorp** | X-Customization-ID: techcorp-v2 | Stock vesting in salary, performance bonus, no overtime, 401k deduction |
| **HealthCare** | X-Customization-ID: healthcare-v1 | Night shift +15%, patient satisfaction bonus, complex OT, malpractice deduction |
| **Manufacturing** | X-Customization-ID: manufacturing-v1 | Piece-rate salary, safety bonus, 2x weekend OT, union dues |

### 4.2 Test Commands

```bash
# TechCorp Payroll
curl -X GET "http://localhost:8084/api/payroll/calculate/1?pay_period=2026-01" \
  -H "X-Tenant-ID: tenant_001" \
  -H "X-Customization-ID: techcorp-v2"

# HealthCare Payroll  
curl -X GET "http://localhost:8084/api/payroll/calculate/1?pay_period=2026-01" \
  -H "X-Tenant-ID: tenant_002" \
  -H "X-Customization-ID: healthcare-v1"

# Manufacturing Payroll
curl -X GET "http://localhost:8084/api/payroll/calculate/1?pay_period=2026-01" \
  -H "X-Tenant-ID: tenant_003" \
  -H "X-Customization-ID: manufacturing-v1"
```

---

## Timeline Summary

| Phase | Tasks | Duration |
|-------|-------|----------|
| **Phase 1** | Python TABEPM SDK | 3-4 days |
| **Phase 2** | Payroll Service Core | 4-5 days |
| **Phase 3** | Tenant Customizations | 2-3 days |
| **Phase 4** | Testing & Docs | 2-3 days |
| **Total** | | **11-15 days** |

---

## Requirements

### Python Dependencies (`requirements.txt`)

```
fastapi==0.109.0
uvicorn==0.27.0
pydantic==2.5.3
sqlalchemy==2.0.25
alembic==1.13.1
httpx==0.26.0
cachetools==5.3.2
python-dotenv==1.0.0
pytest==7.4.4
pytest-asyncio==0.23.3
```

### Environment Variables

```bash
# TABEPM SDK
TABEPM_URL=http://localhost:8085
TABEPM_CACHE_TTL=300
TABEPM_TIMEOUT=10.0

# Payroll Service
DATABASE_URL=postgresql://postgres:password@localhost:5432/sanrats_hr
PAYROLL_SERVICE_PORT=8084
```

---

## Key Research Value

This implementation proves:

1. **Language Agnostic Architecture:** Java TABEPM Service works with Python SDK
2. **Protocol Standardization:** HTTP/JSON is the universal contract
3. **Decorator Parity:** Python `@extension_point` = Java `@ExtensionPoint`
4. **SDK Portability:** 66% of SDK code is reusable logic, only 34% is Python-specific
5. **Real Business Scenario:** Payroll has genuinely different rules per industry

---

## Files to Create (Summary)

| # | File | Purpose |
|---|------|---------|
| 1 | `tabepm_sdk/__init__.py` | SDK package exports |
| 2 | `tabepm_sdk/decorator.py` | @extension_point decorator |
| 3 | `tabepm_sdk/client.py` | TABEPM HTTP client |
| 4 | `tabepm_sdk/invoker.py` | Customization HTTP invoker |
| 5 | `tabepm_sdk/cache.py` | Local binding cache |
| 6 | `tabepm_sdk/models.py` | Pydantic models |
| 7 | `tabepm_sdk/context.py` | Request context (thread-local) |
| 8 | `tabepm_sdk/config.py` | SDK configuration |
| 9 | `app/main.py` | FastAPI entry point |
| 10 | `app/services/payroll_service.py` | Business logic with extension points |
| 11 | `app/api/routes/payroll.py` | REST endpoints |
| 12 | `app/schemas/*.py` | Pydantic schemas |
| 13 | `requirements.txt` | Dependencies |
| 14 | `Dockerfile` | Container build |

---

*This plan is ready for implementation with Claude Code or manual development.*
