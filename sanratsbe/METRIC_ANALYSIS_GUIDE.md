# Metric Analysis Guide: Before System vs TABEPM (After System)

## Purpose

This guide provides step-by-step instructions to collect quantitative metrics from both the **Before System** (monolithic HR-Payroll on port 9090) and the **After System** (TABEPM microservices on ports 8081-8093). The collected data will be used to prove the architectural advantages of the TABEPM extension point approach in the research paper.

---

## Prerequisites

### Install Required Tools

Run these commands once to install the measurement tools:

```bash
# 1. Install cloc (Count Lines of Code)
npm install -g cloc

# 2. Install k6 (Load Testing) - via Chocolatey on Windows
choco install k6

# 3. Install Python dependencies (for chart generation)
pip install matplotlib pandas tabulate
```

### Verify Both Systems Can Run

- **Before System**: Monolithic app on `http://localhost:9090/api`
- **After System**: Docker Compose services on ports `8081-8093`

---

## PHASE 1: Static Code Metrics

These metrics are collected by analyzing the source code without running the application.

### Step 1.1: Lines of Code (LOC)

Run `cloc` on both project roots.

**Before System:**
```bash
cloc <path-to-before-system>/src --include-lang=Java --by-file --csv --out=before_cloc.csv
cloc <path-to-before-system>/src --include-lang=Java
```

**After System (TABEPM):**
```bash
# All services combined
cloc sanratsbe/tabepm-service/src sanratsbe/employee-service/src sanratsbe/leave-service/src sanratsbe/attendance-service/src sanratsbe/payroll-service/src sanratsbe/common/src sanratsbe/extension-point-sdk/src sanratsbe/techcorp-customizations/src sanratsbe/healthcare-customizations/src sanratsbe/manufacturing-customizations/src --include-lang=Java --by-file --csv --out=after_cloc.csv

# Per-module breakdown
cloc sanratsbe/tabepm-service/src --include-lang=Java
cloc sanratsbe/employee-service/src --include-lang=Java
cloc sanratsbe/leave-service/src --include-lang=Java
cloc sanratsbe/attendance-service/src --include-lang=Java
cloc sanratsbe/payroll-service/src --include-lang=Java
cloc sanratsbe/common/src --include-lang=Java
cloc sanratsbe/extension-point-sdk/src --include-lang=Java
cloc sanratsbe/techcorp-customizations/src --include-lang=Java
cloc sanratsbe/healthcare-customizations/src --include-lang=Java
cloc sanratsbe/manufacturing-customizations/src --include-lang=Java
```

**Record in this table:**

| Metric | Before System | After System |
|--------|--------------|--------------|
| Total Java Files | | |
| Total Lines of Code | | |
| Total Blank Lines | | |
| Total Comment Lines | | |
| Core Service LOC (excl. customizations) | | |
| Customization/Tenant-Specific LOC | | |

---

### Step 1.2: File Count by Purpose

Count files by their functional role.

**Before System:**
```bash
# Controllers
find <path-to-before-system>/src -name "*Controller.java" | wc -l

# Services
find <path-to-before-system>/src -name "*Service*.java" | wc -l

# Entities
find <path-to-before-system>/src -name "*Entity.java" -o -name "*Model.java" | wc -l

# Repositories
find <path-to-before-system>/src -name "*Repository.java" | wc -l

# Config files
find <path-to-before-system>/src -name "*Config*.java" | wc -l

# DTOs
find <path-to-before-system>/src -name "*DTO.java" -o -name "*Request.java" -o -name "*Response.java" | wc -l

# SQL migrations
find <path-to-before-system>/src -name "V*.sql" | wc -l
```

**After System (TABEPM):**
```bash
# Controllers (across all services)
find sanratsbe/*/src -name "*Controller.java" | wc -l

# Services
find sanratsbe/*/src -name "*Service*.java" | wc -l

# Entities
find sanratsbe/*/src -name "*Entity.java" -o -name "*.java" -path "*/entity/*" | wc -l

# Repositories
find sanratsbe/*/src -name "*Repository.java" | wc -l

# Config files
find sanratsbe/*/src -name "*Config*.java" | wc -l

# DTOs
find sanratsbe/*/src -name "*DTO.java" -o -name "*Request.java" -o -name "*Response.java" | wc -l

# SQL migrations
find sanratsbe/*/src -name "V*.sql" | wc -l

# Extension Point SDK files (unique to After System)
find sanratsbe/extension-point-sdk/src -name "*.java" | wc -l
```

**Record in this table:**

| File Category | Before System | After System |
|---------------|--------------|--------------|
| Controllers | | |
| Service Classes | | |
| Entities | | |
| Repositories | | |
| Config Classes | | |
| DTOs | | |
| SQL Migrations | | |
| Extension Point SDK | N/A | |
| Customization Controllers | N/A | |

---

### Step 1.3: Tenant-Specific Code in Core Services

This is the most important static metric. It measures how much tenant-specific logic exists inside core services.

**Before System:**
```bash
# Count lines that reference specific tenants in the core codebase
grep -rn "tenant_001\|techcorp\|TechCorp\|TECHCORP" <path-to-before-system>/src --include="*.java" | wc -l
grep -rn "tenant_002\|healthcare\|HealthCare\|HEALTHCARE" <path-to-before-system>/src --include="*.java" | wc -l
grep -rn "tenant_003\|manufacturing\|Manufacturing\|MANUFACTURING" <path-to-before-system>/src --include="*.java" | wc -l

# Count if/else or switch blocks that branch on tenant
grep -rn "if.*tenant\|switch.*tenant\|case.*tenant" <path-to-before-system>/src --include="*.java" | wc -l

# Show the actual tenant-branching code
grep -rn -A 3 "if.*tenant\|switch.*tenant\|case.*tenant" <path-to-before-system>/src --include="*.java"
```

**After System (TABEPM) - Core services only (exclude customization services):**
```bash
# Count lines that reference specific tenants in CORE services
grep -rn "tenant_001\|techcorp\|TechCorp" sanratsbe/employee-service/src sanratsbe/leave-service/src sanratsbe/attendance-service/src sanratsbe/payroll-service/src --include="*.java" | wc -l
grep -rn "tenant_002\|healthcare\|HealthCare" sanratsbe/employee-service/src sanratsbe/leave-service/src sanratsbe/attendance-service/src sanratsbe/payroll-service/src --include="*.java" | wc -l
grep -rn "tenant_003\|manufacturing\|Manufacturing" sanratsbe/employee-service/src sanratsbe/leave-service/src sanratsbe/attendance-service/src sanratsbe/payroll-service/src --include="*.java" | wc -l

# Count tenant-branching in core services
grep -rn "if.*tenant\|switch.*tenant\|case.*tenant" sanratsbe/employee-service/src sanratsbe/leave-service/src sanratsbe/attendance-service/src sanratsbe/payroll-service/src --include="*.java" | wc -l
```

**Record in this table:**

| Metric | Before System | After System (Core Only) |
|--------|--------------|--------------------------|
| Lines referencing TechCorp in core services | | |
| Lines referencing HealthCare in core services | | |
| Lines referencing Manufacturing in core services | | |
| **Total tenant-specific lines in core services** | | |
| Tenant if/else/switch branches in core services | | |

**Expected result**: Before System has many; After System should have **zero** tenant-specific code in core services.

---

### Step 1.4: Cyclomatic Complexity

Use PMD (Java static analysis tool) to measure cyclomatic complexity.

**Install PMD:**
```bash
# Download PMD
# Windows: https://github.com/pmd/pmd/releases (download zip, extract)
# Or use Maven plugin
```

**Using Maven PMD Plugin (add to pom.xml temporarily):**
```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-pmd-plugin</artifactId>
    <version>3.21.0</version>
    <configuration>
        <rulesets>
            <ruleset>rulesets/java/basic.xml</ruleset>
        </rulesets>
    </configuration>
</plugin>
```

**Before System:**
```bash
cd <path-to-before-system>
mvn pmd:pmd
# Results in target/pmd.xml
```

**After System:**
```bash
cd sanratsbe
# Run for each module
cd employee-service && mvn pmd:pmd && cd ..
cd leave-service && mvn pmd:pmd && cd ..
cd tabepm-service && mvn pmd:pmd && cd ..
```

**Alternative - Use a Python script to estimate complexity:**

Save as `count_complexity.py`:
```python
import os
import re
import sys

def count_complexity(filepath):
    """Estimate cyclomatic complexity by counting decision points."""
    with open(filepath, 'r', encoding='utf-8', errors='ignore') as f:
        content = f.read()

    # Count decision points
    decisions = 0
    patterns = [
        r'\bif\s*\(',
        r'\belse\s+if\s*\(',
        r'\belse\s*\{',
        r'\bfor\s*\(',
        r'\bwhile\s*\(',
        r'\bcase\s+',
        r'\bcatch\s*\(',
        r'\b\?\s*',  # ternary
        r'\b&&\b',
        r'\b\|\|\b',
    ]

    for pattern in patterns:
        decisions += len(re.findall(pattern, content))

    return decisions + 1  # base complexity

def analyze_directory(root_dir):
    results = []
    for dirpath, _, filenames in os.walk(root_dir):
        for filename in filenames:
            if filename.endswith('.java'):
                filepath = os.path.join(dirpath, filename)
                complexity = count_complexity(filepath)
                results.append((filepath, complexity))

    results.sort(key=lambda x: x[1], reverse=True)
    return results

if __name__ == '__main__':
    directory = sys.argv[1] if len(sys.argv) > 1 else '.'
    results = analyze_directory(directory)

    total = sum(c for _, c in results)
    avg = total / len(results) if results else 0

    print(f"\n{'='*60}")
    print(f"CYCLOMATIC COMPLEXITY REPORT")
    print(f"Directory: {directory}")
    print(f"{'='*60}")
    print(f"Total Files:          {len(results)}")
    print(f"Total Complexity:     {total}")
    print(f"Average Complexity:   {avg:.1f}")
    print(f"Max Complexity:       {results[0][1] if results else 0}")
    print(f"\nTop 10 Most Complex Files:")
    print(f"{'-'*60}")
    for filepath, complexity in results[:10]:
        short = os.path.relpath(filepath, directory)
        print(f"  {complexity:4d}  {short}")
    print(f"{'='*60}")
```

**Run:**
```bash
# Before System
python count_complexity.py <path-to-before-system>/src

# After System - All modules
python count_complexity.py sanratsbe/employee-service/src
python count_complexity.py sanratsbe/leave-service/src
python count_complexity.py sanratsbe/tabepm-service/src
python count_complexity.py sanratsbe/techcorp-customizations/src
python count_complexity.py sanratsbe/healthcare-customizations/src
python count_complexity.py sanratsbe/manufacturing-customizations/src
```

**Record in this table:**

| Metric | Before System | After System |
|--------|--------------|--------------|
| Total Cyclomatic Complexity | | |
| Average Complexity per File | | |
| Max Complexity (single file) | | |
| Files with Complexity > 20 | | |

---

## PHASE 2: Performance Metrics

These metrics require running both systems and sending HTTP requests.

### Step 2.1: Install k6 Load Testing Tool

```bash
# Windows (via Chocolatey)
choco install k6

# Or download from https://k6.io/docs/get-started/installation/
```

### Step 2.2: Before System Performance Test

Save as `before_system_test.js`:

```javascript
import http from 'k6/http';
import { check, sleep, group } from 'k6';
import { Trend, Counter } from 'k6/metrics';

// Custom metrics
const getEmployeesTrend = new Trend('get_employees_duration');
const createEmployeeTrend = new Trend('create_employee_duration');
const getLeaveBalanceTrend = new Trend('get_leave_balance_duration');
const checkEligibilityTrend = new Trend('check_eligibility_duration');
const createLeaveTrend = new Trend('create_leave_duration');
const errorCounter = new Counter('errors');

export let options = {
    scenarios: {
        // Scenario 1: Low load
        low_load: {
            executor: 'constant-vus',
            vus: 5,
            duration: '30s',
            tags: { scenario: 'low_load' },
        },
        // Scenario 2: Medium load
        medium_load: {
            executor: 'constant-vus',
            vus: 25,
            duration: '30s',
            startTime: '35s',
            tags: { scenario: 'medium_load' },
        },
        // Scenario 3: High load
        high_load: {
            executor: 'constant-vus',
            vus: 50,
            duration: '30s',
            startTime: '70s',
            tags: { scenario: 'high_load' },
        },
    },
    thresholds: {
        http_req_duration: ['p(95)<2000'],
    },
};

const BASE_URL = 'http://localhost:9090/api';
const TENANTS = ['tenant_001', 'tenant_002', 'tenant_003'];
// Use a valid employee ID from the before system
const EMPLOYEE_ID = 'a1b2c3d4-e5f6-4a5b-8c9d-0e1f2a3b4c5d';

export default function () {
    const tenant = TENANTS[Math.floor(Math.random() * TENANTS.length)];
    const headers = {
        'X-Tenant-ID': tenant,
        'Content-Type': 'application/json',
    };

    // Test 1: GET all employees
    group('GET /employees', function () {
        let res = http.get(`${BASE_URL}/employees`, { headers });
        getEmployeesTrend.add(res.timings.duration);
        if (!check(res, { 'status 200': (r) => r.status === 200 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.2);

    // Test 2: POST create employee (with validation)
    group('POST /employees', function () {
        let payload = JSON.stringify({
            fullName: 'Load Test User ' + Date.now(),
            email: `loadtest-${Date.now()}-${Math.random().toString(36).substr(2, 5)}@techcorp.com`,
            department: 'Engineering',
            position: 'Developer',
            hireDate: '2024-01-15',
            metadata: { githubUsername: 'test-user' },
        });
        let res = http.post(`${BASE_URL}/employees`, payload, { headers });
        createEmployeeTrend.add(res.timings.duration);
        if (!check(res, { 'status 2xx': (r) => r.status >= 200 && r.status < 300 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.2);

    // Test 3: GET leave balance
    group('GET /leaves/balance', function () {
        let res = http.get(`${BASE_URL}/leaves/balance/${EMPLOYEE_ID}/ANNUAL`, { headers });
        getLeaveBalanceTrend.add(res.timings.duration);
        if (!check(res, { 'status 2xx': (r) => r.status >= 200 && r.status < 300 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.2);

    // Test 4: POST check eligibility
    group('POST /leaves/check-eligibility', function () {
        let payload = JSON.stringify({
            employeeId: EMPLOYEE_ID,
            leaveType: 'ANNUAL',
            startDate: '2026-06-01',
            endDate: '2026-06-03',
            reason: 'Load test',
        });
        let res = http.post(`${BASE_URL}/leaves/check-eligibility`, payload, { headers });
        checkEligibilityTrend.add(res.timings.duration);
        if (!check(res, { 'status 2xx': (r) => r.status >= 200 && r.status < 300 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.2);

    // Test 5: POST create leave
    group('POST /leaves', function () {
        let payload = JSON.stringify({
            employeeId: EMPLOYEE_ID,
            leaveType: 'ANNUAL',
            startDate: '2026-07-01',
            endDate: '2026-07-02',
            reason: 'Load test leave',
        });
        let res = http.post(`${BASE_URL}/leaves`, payload, { headers });
        createLeaveTrend.add(res.timings.duration);
        if (!check(res, { 'status 2xx': (r) => r.status >= 200 && r.status < 300 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.3);
}
```

**Run:**
```bash
k6 run before_system_test.js --out csv=before_system_results.csv
```

### Step 2.3: After System (TABEPM) Performance Test

Save as `after_system_test.js`:

```javascript
import http from 'k6/http';
import { check, sleep, group } from 'k6';
import { Trend, Counter } from 'k6/metrics';

// Custom metrics
const getEmployeesTrend = new Trend('get_employees_duration');
const createEmployeeTrend = new Trend('create_employee_duration');
const getLeaveBalanceTrend = new Trend('get_leave_balance_duration');
const checkEligibilityTrend = new Trend('check_eligibility_duration');
const createLeaveTrend = new Trend('create_leave_duration');
const loginTrend = new Trend('login_duration');
const errorCounter = new Counter('errors');

export let options = {
    scenarios: {
        low_load: {
            executor: 'constant-vus',
            vus: 5,
            duration: '30s',
            tags: { scenario: 'low_load' },
        },
        medium_load: {
            executor: 'constant-vus',
            vus: 25,
            duration: '30s',
            startTime: '35s',
            tags: { scenario: 'medium_load' },
        },
        high_load: {
            executor: 'constant-vus',
            vus: 50,
            duration: '30s',
            startTime: '70s',
            tags: { scenario: 'high_load' },
        },
    },
    thresholds: {
        http_req_duration: ['p(95)<2000'],
    },
};

const TABEPM_URL = 'http://localhost:8085';
const EMPLOYEE_URL = 'http://localhost:8081';
const LEAVE_URL = 'http://localhost:8082';

const TENANTS = [
    { id: 'tenant_001', username: 'techcorp_admin', password: 'password123' },
    { id: 'tenant_002', username: 'healthcare_admin', password: 'password123' },
    { id: 'tenant_003', username: 'manufacturing_admin', password: 'password123' },
];

// Get token once during setup
export function setup() {
    let tokens = {};
    for (let tenant of TENANTS) {
        let loginRes = http.post(
            `${TABEPM_URL}/api/v1/auth/login`,
            JSON.stringify({ username: tenant.username, password: tenant.password }),
            { headers: { 'Content-Type': 'application/json' } }
        );
        let body = JSON.parse(loginRes.body);
        if (body.success) {
            tokens[tenant.id] = body.data.accessToken;
        }
    }
    return { tokens };
}

export default function (data) {
    const tenantIndex = Math.floor(Math.random() * TENANTS.length);
    const tenant = TENANTS[tenantIndex];
    const token = data.tokens[tenant.id];

    if (!token) {
        errorCounter.add(1);
        return;
    }

    const headers = {
        'X-Tenant-ID': tenant.id,
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json',
    };

    // Test 1: GET all employees
    group('GET /employees', function () {
        let res = http.get(`${EMPLOYEE_URL}/api/employees`, { headers });
        getEmployeesTrend.add(res.timings.duration);
        if (!check(res, { 'status 200': (r) => r.status === 200 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.2);

    // Test 2: POST create employee (triggers extension point)
    group('POST /employees', function () {
        let payload = JSON.stringify({
            fullName: 'Load Test User ' + Date.now(),
            email: `loadtest-${Date.now()}-${Math.random().toString(36).substr(2, 5)}@techcorp.com`,
            department: 'Engineering',
            position: 'Developer',
            hireDate: '2024-01-15',
            metadata: { githubUsername: 'test-user' },
        });
        let res = http.post(`${EMPLOYEE_URL}/api/employees`, payload, { headers });
        createEmployeeTrend.add(res.timings.duration);
        if (!check(res, { 'status 2xx': (r) => r.status >= 200 && r.status < 300 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.2);

    // Test 3: GET leave balance (triggers extension point)
    group('GET /leaves/balance', function () {
        let res = http.get(`${LEAVE_URL}/api/leaves/balance/1?year=2026`, { headers });
        getLeaveBalanceTrend.add(res.timings.duration);
        if (!check(res, { 'status 2xx': (r) => r.status >= 200 && r.status < 300 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.2);

    // Test 4: GET leave eligibility
    group('GET /leaves/eligibility', function () {
        let res = http.get(`${LEAVE_URL}/api/leaves/eligibility/1/ANNUAL?days=3`, { headers });
        checkEligibilityTrend.add(res.timings.duration);
        if (!check(res, { 'status 2xx': (r) => r.status >= 200 && r.status < 300 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.2);

    // Test 5: POST create leave
    group('POST /leaves', function () {
        let payload = JSON.stringify({
            employeeId: 1,
            leaveType: 'ANNUAL',
            startDate: '2026-08-01',
            endDate: '2026-08-02',
            reason: 'Load test leave',
        });
        let res = http.post(`${LEAVE_URL}/api/leaves`, payload, { headers });
        createLeaveTrend.add(res.timings.duration);
        if (!check(res, { 'status 2xx': (r) => r.status >= 200 && r.status < 300 })) {
            errorCounter.add(1);
        }
    });

    sleep(0.3);
}
```

**Run:**
```bash
k6 run after_system_test.js --out csv=after_system_results.csv
```

### Step 2.4: Resource Usage During Load Test

Run this in a **separate terminal** while the k6 tests are running:

```bash
# Monitor Docker container resource usage (After System)
docker stats --no-stream --format "table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}\t{{.NetIO}}" | grep sanrats > after_system_resources.txt

# Run multiple snapshots during the test (every 5 seconds for 2 minutes)
for i in $(seq 1 24); do
    echo "--- Snapshot $i ---" >> after_system_resources.txt
    docker stats --no-stream --format "table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}" | grep sanrats >> after_system_resources.txt
    sleep 5
done
```

For the Before System, monitor its single process:
```bash
# If running as a Java process
# Use Task Manager or:
wmic process where "name='java.exe'" get ProcessId,WorkingSetSize,KernelModeTime,UserModeTime
```

### Step 2.5: Record Performance Results

**Fill this table from the k6 output:**

| Endpoint | Metric | Before System | After System | Overhead |
|----------|--------|--------------|--------------|----------|
| GET /employees | Avg (ms) | | | |
| GET /employees | P95 (ms) | | | |
| POST /employees | Avg (ms) | | | |
| POST /employees | P95 (ms) | | | |
| GET /leaves/balance | Avg (ms) | | | |
| GET /leaves/balance | P95 (ms) | | | |
| Check Eligibility | Avg (ms) | | | |
| Check Eligibility | P95 (ms) | | | |
| POST /leaves | Avg (ms) | | | |
| POST /leaves | P95 (ms) | | | |

**Throughput table:**

| Load Level | Before System (req/s) | After System (req/s) |
|------------|----------------------|---------------------|
| Low (5 VUs) | | |
| Medium (25 VUs) | | |
| High (50 VUs) | | |

**Resource usage table:**

| Metric | Before System | After System |
|--------|--------------|--------------|
| CPU Usage (avg %) | | |
| Memory Usage (avg MB) | | |
| Total Container Memory | N/A | |

---

## PHASE 3: Maintainability / Change Impact Metrics

This is the most important metric category for proving the architecture's value.

### Step 3.1: Scenario Analysis - "Add a 4th Tenant"

Simulate adding a new tenant called "RetailCo" with these requirements:
- Employee validation: Requires retail certification
- Leave policy: Seasonal restrictions (no leave during holiday season)
- Leave balance: Standard 20 days

**Before System - list all files you would need to change:**

```bash
# Search for where tenant-specific logic exists
grep -rn "tenant_001\|tenant_002\|tenant_003\|TechCorp\|HealthCare\|Manufacturing" <path-to-before-system>/src --include="*.java" -l
```

Count the files and estimate lines changed. Record:

| Change Required | Before System | After System |
|----------------|--------------|--------------|
| New files created | | |
| Existing files modified | | |
| Estimated lines added | | |
| Estimated lines modified | | |
| Services that need redeployment | | |
| Downtime required? | | |
| Risk of affecting other tenants | | |

**After System - what you would need:**
1. Add tenant record in `tabepm.tenants` table (1 SQL INSERT)
2. Create `retailco-customizations` service (new Spring Boot app)
3. Add customization records in `tabepm.customizations` (SQL INSERTs)
4. Add binding records in `tabepm.extension_bindings` (SQL INSERTs)
5. Add to `docker-compose.yml` (new service block)
6. **Zero changes to employee-service, leave-service, or any core service**

### Step 3.2: Scenario Analysis - "Change One Tenant's Business Rule"

Scenario: TechCorp changes from "Unlimited PTO" to "25 days annual leave".

**Before System:**
```bash
# Find where TechCorp leave logic is
grep -rn -B 2 -A 5 "unlimited\|UNLIMITED\|999\|techcorp.*leave\|tenant_001.*leave" <path-to-before-system>/src --include="*.java"
```

**After System:**
```bash
# Only this file needs to change
grep -rn -B 2 -A 5 "unlimited\|UNLIMITED\|999" sanratsbe/techcorp-customizations/src --include="*.java"
```

Record:

| Metric | Before System | After System |
|--------|--------------|--------------|
| Files changed | | |
| Services redeployed | | |
| Other tenants affected? | Yes / No | Yes / No |
| Core service code changed? | Yes / No | Yes / No |

### Step 3.3: Scenario Analysis - "Add a New Extension Point"

Scenario: Add `payroll.bonus.calculation` extension point so each tenant can define their own bonus formula.

**Before System - what you would need:**
- Add if/else/switch in the payroll service for each tenant
- Modify the same class/file that handles payroll for all tenants

**After System - what you would need:**
1. Define extension point in DB (1 SQL INSERT)
2. Add `@ExtensionPoint` annotation to the bonus method
3. Each tenant implements their bonus controller in their customization service
4. Add bindings in DB

Record:

| Metric | Before System | After System |
|--------|--------------|--------------|
| Core service files changed | | |
| Lines of tenant-specific code added to core | | |
| Can deploy without affecting existing tenants? | Yes / No | Yes / No |

### Step 3.4: Coupling Metric

Count how many direct dependencies exist between tenant-specific code and core service code.

**Before System:**
```bash
# Count imports/references from core service to tenant-specific classes
grep -rn "import.*tenant\|import.*techcorp\|import.*healthcare\|import.*manufacturing" <path-to-before-system>/src --include="*.java" | wc -l
```

**After System:**
```bash
# Core services should have ZERO references to tenant-specific code
grep -rn "import.*techcorp\|import.*healthcare\|import.*manufacturing" sanratsbe/employee-service/src sanratsbe/leave-service/src sanratsbe/attendance-service/src sanratsbe/payroll-service/src --include="*.java" | wc -l
```

**Record:**

| Metric | Before System | After System |
|--------|--------------|--------------|
| Tenant-specific imports in core services | | |
| Core-to-customization coupling (direct) | | |
| Customization-to-core coupling (direct) | | |

---

## PHASE 4: Architectural Quality Metrics

### Step 4.1: Deployment Independence

| Metric | Before System | After System |
|--------|--------------|--------------|
| Number of deployable units | 1 | 10 |
| Can deploy tenant changes independently? | No | Yes |
| Can rollback one tenant without affecting others? | No | Yes |
| Can scale one service independently? | No | Yes |

### Step 4.2: Fault Isolation

Test what happens when a customization fails.

**After System test:**
```bash
# 1. Stop TechCorp customization service
docker stop sanrats-techcorp

# 2. Test if HealthCare still works (should work fine)
curl -s -X GET "http://localhost:8082/api/leaves/balance/1?year=2026" \
  -H "Authorization: Bearer <healthcare_token>" \
  -H "X-Tenant-ID: tenant_002"

# 3. Test if TechCorp falls back gracefully
curl -s -X GET "http://localhost:8082/api/leaves/balance/1?year=2026" \
  -H "Authorization: Bearer <techcorp_token>" \
  -H "X-Tenant-ID: tenant_001"

# 4. Restart TechCorp
docker start sanrats-techcorp
```

**Record:**

| Scenario | Before System | After System |
|----------|--------------|--------------|
| TechCorp service fails | All tenants affected | Only TechCorp, with fallback |
| HealthCare service fails | All tenants affected | Only HealthCare, with fallback |
| Core employee service fails | All tenants down | All tenants down (expected) |

### Step 4.3: Runtime Configurability

| Capability | Before System | After System |
|------------|--------------|--------------|
| Activate/deactivate tenant customization without code change | No | Yes (binding `is_active` flag) |
| Change customization endpoint without rebuild | No | Yes (update DB record) |
| Add new customization at runtime | No | Yes (register + bind) |
| A/B test two customization versions | No | Yes (priority-based bindings) |

---

## PHASE 5: Generate Charts and Final Report

### Step 5.1: Generate Comparison Charts

Save as `generate_charts.py`:

```python
import matplotlib.pyplot as plt
import numpy as np

# ===================================================
# UPDATE THESE VALUES WITH YOUR ACTUAL MEASUREMENTS
# ===================================================

# Performance: Average response times (ms)
endpoints = ['GET\n/employees', 'POST\n/employees', 'GET\n/balance', 'Check\nEligibility', 'POST\n/leaves']
before_avg = [0, 0, 0, 0, 0]   # <-- Fill with Before System values
after_avg  = [0, 0, 0, 0, 0]   # <-- Fill with After System values

# Throughput (req/sec)
load_levels = ['Low\n(5 VUs)', 'Medium\n(25 VUs)', 'High\n(50 VUs)']
before_throughput = [0, 0, 0]   # <-- Fill with Before System values
after_throughput  = [0, 0, 0]   # <-- Fill with After System values

# Code metrics
code_categories = ['Total\nLOC', 'Tenant-Specific\nLOC in Core', 'Files Changed\nto Add Tenant', 'Services\nRedeployed']
before_code = [0, 0, 0, 0]     # <-- Fill with Before System values
after_code  = [0, 0, 0, 0]     # <-- Fill with After System values

# ===================================================
# CHART 1: Response Time Comparison
# ===================================================
fig, axes = plt.subplots(2, 2, figsize=(14, 10))

x = np.arange(len(endpoints))
width = 0.35

ax1 = axes[0, 0]
bars1 = ax1.bar(x - width/2, before_avg, width, label='Before System', color='#e74c3c', alpha=0.8)
bars2 = ax1.bar(x + width/2, after_avg, width, label='After System (TABEPM)', color='#2ecc71', alpha=0.8)
ax1.set_ylabel('Response Time (ms)')
ax1.set_title('Average Response Time per Endpoint')
ax1.set_xticks(x)
ax1.set_xticklabels(endpoints, fontsize=8)
ax1.legend()
ax1.grid(axis='y', alpha=0.3)

# Add value labels on bars
for bar in bars1:
    if bar.get_height() > 0:
        ax1.annotate(f'{bar.get_height():.0f}',
                     xy=(bar.get_x() + bar.get_width() / 2, bar.get_height()),
                     xytext=(0, 3), textcoords="offset points", ha='center', va='bottom', fontsize=7)
for bar in bars2:
    if bar.get_height() > 0:
        ax1.annotate(f'{bar.get_height():.0f}',
                     xy=(bar.get_x() + bar.get_width() / 2, bar.get_height()),
                     xytext=(0, 3), textcoords="offset points", ha='center', va='bottom', fontsize=7)

# ===================================================
# CHART 2: Throughput Comparison
# ===================================================
ax2 = axes[0, 1]
x2 = np.arange(len(load_levels))
bars3 = ax2.bar(x2 - width/2, before_throughput, width, label='Before System', color='#e74c3c', alpha=0.8)
bars4 = ax2.bar(x2 + width/2, after_throughput, width, label='After System (TABEPM)', color='#2ecc71', alpha=0.8)
ax2.set_ylabel('Requests per Second')
ax2.set_title('Throughput Under Load')
ax2.set_xticks(x2)
ax2.set_xticklabels(load_levels, fontsize=9)
ax2.legend()
ax2.grid(axis='y', alpha=0.3)

# ===================================================
# CHART 3: Code Metrics Comparison
# ===================================================
ax3 = axes[1, 0]
x3 = np.arange(len(code_categories))
bars5 = ax3.bar(x3 - width/2, before_code, width, label='Before System', color='#e74c3c', alpha=0.8)
bars6 = ax3.bar(x3 + width/2, after_code, width, label='After System (TABEPM)', color='#2ecc71', alpha=0.8)
ax3.set_ylabel('Count')
ax3.set_title('Code / Maintainability Metrics')
ax3.set_xticks(x3)
ax3.set_xticklabels(code_categories, fontsize=8)
ax3.legend()
ax3.grid(axis='y', alpha=0.3)

# ===================================================
# CHART 4: Architectural Quality Radar
# ===================================================
ax4 = axes[1, 1]
categories_radar = ['Deployment\nIndependence', 'Fault\nIsolation', 'Runtime\nConfigurability', 'Extensibility', 'Tenant\nIsolation']
# Score each 0-10
before_scores = [2, 2, 1, 3, 5]   # <-- Adjust scores
after_scores  = [9, 9, 9, 9, 9]   # <-- Adjust scores

angles = np.linspace(0, 2 * np.pi, len(categories_radar), endpoint=False).tolist()
before_scores_plot = before_scores + [before_scores[0]]
after_scores_plot = after_scores + [after_scores[0]]
angles += angles[:1]

ax4 = plt.subplot(224, polar=True)
ax4.plot(angles, before_scores_plot, 'o-', linewidth=2, label='Before System', color='#e74c3c')
ax4.fill(angles, before_scores_plot, alpha=0.15, color='#e74c3c')
ax4.plot(angles, after_scores_plot, 'o-', linewidth=2, label='After System (TABEPM)', color='#2ecc71')
ax4.fill(angles, after_scores_plot, alpha=0.15, color='#2ecc71')
ax4.set_xticks(angles[:-1])
ax4.set_xticklabels(categories_radar, fontsize=7)
ax4.set_ylim(0, 10)
ax4.set_title('Architectural Quality (0-10)', pad=20)
ax4.legend(loc='lower right', fontsize=7)

plt.tight_layout(pad=2.0)
plt.savefig('metric_comparison_charts.png', dpi=200, bbox_inches='tight')
plt.savefig('metric_comparison_charts.pdf', bbox_inches='tight')
print("Charts saved: metric_comparison_charts.png / .pdf")
plt.show()
```

**Run:**
```bash
python generate_charts.py
```

### Step 5.2: Summary Results Table

After collecting all metrics, fill this final summary:

```
============================================================
         METRIC ANALYSIS SUMMARY
         Before System vs TABEPM (After System)
============================================================

1. PERFORMANCE (Weight: 40%)
------------------------------------------------------------
Avg Response Time Overhead:    ___ms (After - Before)
P95 Response Time Overhead:    ___ms
Throughput Difference:         ___% (lower/higher)
Performance Score:             ___/100

2. MAINTAINABILITY (Weight: 30%)
------------------------------------------------------------
Files to Change (Add Tenant):  Before: ___ | After: ___
LOC to Change (Add Tenant):    Before: ___ | After: ___
Services Redeployed:           Before: ___ | After: ___
Tenant-Specific Code in Core:  Before: ___ | After: ___
Maintainability Score:         ___/100

3. ARCHITECTURAL QUALITY (Weight: 30%)
------------------------------------------------------------
Deployment Independence:       Before: ___/10 | After: ___/10
Fault Isolation:               Before: ___/10 | After: ___/10
Runtime Configurability:       Before: ___/10 | After: ___/10
Extensibility:                 Before: ___/10 | After: ___/10
Architecture Score:            ___/100

WEIGHTED TOTAL SCORE:
Before System:  (___×0.4) + (___×0.3) + (___×0.3) = ___/100
After System:   (___×0.4) + (___×0.3) + (___×0.3) = ___/100
============================================================
```

---

## Execution Checklist

Run in this order:

- [ ] **Phase 1.1**: Run `cloc` on both systems
- [ ] **Phase 1.2**: Count files by purpose
- [ ] **Phase 1.3**: Count tenant-specific code in core services
- [ ] **Phase 1.4**: Run complexity analysis
- [ ] **Phase 2.1**: Install k6
- [ ] **Phase 2.2**: Start Before System, run `before_system_test.js`
- [ ] **Phase 2.3**: Start After System (docker-compose), run `after_system_test.js`
- [ ] **Phase 2.4**: Collect resource usage during tests
- [ ] **Phase 2.5**: Fill performance results tables
- [ ] **Phase 3.1**: Analyze "Add 4th Tenant" scenario
- [ ] **Phase 3.2**: Analyze "Change One Tenant's Rule" scenario
- [ ] **Phase 3.3**: Analyze "Add New Extension Point" scenario
- [ ] **Phase 3.4**: Measure coupling
- [ ] **Phase 4.1**: Score deployment independence
- [ ] **Phase 4.2**: Test fault isolation
- [ ] **Phase 4.3**: Score runtime configurability
- [ ] **Phase 5.1**: Generate charts
- [ ] **Phase 5.2**: Calculate weighted scores

---

**End of Metric Analysis Guide**
