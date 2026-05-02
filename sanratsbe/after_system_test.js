import http from 'k6/http';
import { check, sleep, group } from 'k6';
import { Trend, Counter, Rate } from 'k6/metrics';

// Custom metrics per endpoint
const getEmployeesTrend     = new Trend('get_employees_duration');
const createEmployeeTrend   = new Trend('create_employee_duration');
const getLeaveBalanceTrend  = new Trend('get_leave_balance_duration');
const checkEligibilityTrend = new Trend('check_eligibility_duration');
const createLeaveTrend      = new Trend('create_leave_duration');
const errorCounter          = new Counter('errors');
const errorRate             = new Rate('error_rate');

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
        http_req_duration: ['p(95)<3000'],
        error_rate: ['rate<0.1'],
    },
};

const TABEPM_URL  = 'http://localhost:8085';
const EMPLOYEE_URL = 'http://localhost:8081';
const LEAVE_URL   = 'http://localhost:8082';

const TENANTS = [
    { id: 'tenant_001', username: 'techcorp_admin',       password: 'password123' },
    { id: 'tenant_002', username: 'healthcare_admin',     password: 'password123' },
    { id: 'tenant_003', username: 'manufacturing_admin',  password: 'password123' },
];

// Login once per tenant, share tokens across all VUs
export function setup() {
    let tokens = {};
    for (let tenant of TENANTS) {
        let res = http.post(
            `${TABEPM_URL}/api/v1/auth/login`,
            JSON.stringify({ username: tenant.username, password: tenant.password }),
            { headers: { 'Content-Type': 'application/json' } }
        );
        let body = JSON.parse(res.body);
        if (body.success && body.data && body.data.accessToken) {
            tokens[tenant.id] = body.data.accessToken;
            console.log(`Login OK for ${tenant.id}`);
        } else {
            console.error(`Login FAILED for ${tenant.id}: ${res.body}`);
        }
    }
    return { tokens };
}

export default function (data) {
    // Rotate across tenants per VU iteration
    const tenant = TENANTS[(__VU - 1) % TENANTS.length];
    const token  = data.tokens[tenant.id];

    if (!token) {
        errorCounter.add(1);
        errorRate.add(1);
        return;
    }

    const headers = {
        'X-Tenant-ID':   tenant.id,
        'Authorization': `Bearer ${token}`,
        'Content-Type':  'application/json',
    };

    // --- Test 1: GET all employees ---
    group('GET /employees', function () {
        let res = http.get(`${EMPLOYEE_URL}/api/employees`, { headers });
        getEmployeesTrend.add(res.timings.duration);
        let ok = check(res, { 'employees 200': (r) => r.status === 200 });
        errorRate.add(!ok);
        if (!ok) errorCounter.add(1);
    });

    sleep(0.2);

    // --- Test 2: POST create employee (triggers extension point) ---
    // DTO fields: fullName, email, department, metadata only
    group('POST /employees', function () {
        let ts = Date.now();
        let rand = Math.random().toString(36).substring(2, 8);
        let payload = JSON.stringify({
            fullName:   `Load Test ${rand}`,
            email:      `lt-${ts}-${rand}@loadtest.com`,
            department: 'Engineering',
            metadata:   { source: 'k6-load-test' },
        });
        let res = http.post(`${EMPLOYEE_URL}/api/employees`, payload, { headers });
        createEmployeeTrend.add(res.timings.duration);
        let ok = check(res, { 'create employee 2xx': (r) => r.status >= 200 && r.status < 300 });
        errorRate.add(!ok);
        if (!ok) errorCounter.add(1);
    });

    sleep(0.2);

    // --- Test 3: GET leave balance (triggers customization extension point) ---
    group('GET /leaves/balance', function () {
        let res = http.get(`${LEAVE_URL}/api/leaves/balance/1?year=2026`, { headers });
        getLeaveBalanceTrend.add(res.timings.duration);
        let ok = check(res, { 'leave balance 2xx': (r) => r.status >= 200 && r.status < 300 });
        errorRate.add(!ok);
        if (!ok) errorCounter.add(1);
    });

    sleep(0.2);

    // --- Test 4: GET leave eligibility ---
    group('GET /leaves/eligibility', function () {
        let res = http.get(`${LEAVE_URL}/api/leaves/eligibility/1/ANNUAL?days=3`, { headers });
        checkEligibilityTrend.add(res.timings.duration);
        let ok = check(res, { 'eligibility 2xx': (r) => r.status >= 200 && r.status < 300 });
        errorRate.add(!ok);
        if (!ok) errorCounter.add(1);
    });

    sleep(0.2);

    // --- Test 5: POST create leave request ---
    // Use tenant_001 (TechCorp) which has unlimited ANNUAL leave (999 days)
    // Other tenants exhausted balance in previous seeding runs
    group('POST /leaves', function () {
        let year  = 2027 + Math.floor(Math.random() * 3);
        let month = String(1 + Math.floor(Math.random() * 11)).padStart(2, '0');
        let day   = String(1 + Math.floor(Math.random() * 27)).padStart(2, '0');
        let startDate = `${year}-${month}-${day}`;
        let endDate   = `${year}-${month}-${String(parseInt(day) + 1).padStart(2, '0')}`;
        let leaveHeaders = {
            'X-Tenant-ID':   'tenant_001',
            'Authorization': `Bearer ${data.tokens['tenant_001']}`,
            'Content-Type':  'application/json',
        };
        let payload = JSON.stringify({
            employeeId: 1,
            leaveType:  'ANNUAL',
            startDate:  startDate,
            endDate:    endDate,
            reason:     'k6 load test',
        });
        let res = http.post(`${LEAVE_URL}/api/leaves`, payload, { headers: leaveHeaders });
        createLeaveTrend.add(res.timings.duration);
        let ok = check(res, { 'create leave 2xx': (r) => r.status >= 200 && r.status < 300 });
        errorRate.add(!ok);
        if (!ok) errorCounter.add(1);
    });

    sleep(0.3);
}
