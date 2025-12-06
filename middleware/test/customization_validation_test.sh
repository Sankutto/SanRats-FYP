#!/usr/bin/env bash
# Comprehensive Customization Validation Test Suite
# Tests all scenarios for customization ID validation

set -e

API_BASE="http://localhost:8080/api/v1"
MOCK_BACKEND="http://localhost:8081"

# Colors for output
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Test counters
TESTS_PASSED=0
TESTS_FAILED=0
TOTAL_TESTS=0

# Function to print test header
print_test() {
    echo -e "\n${BLUE}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
    echo -e "${BLUE}TEST $1: $2${NC}"
    echo -e "${BLUE}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
}

# Function to assert HTTP status
assert_status() {
    local expected=$1
    local actual=$2
    local test_name=$3
    
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    
    if [ "$actual" -eq "$expected" ]; then
        echo -e "${GREEN}✓ PASS${NC}: $test_name (Status: $actual)"
        TESTS_PASSED=$((TESTS_PASSED + 1))
    else
        echo -e "${RED}✗ FAIL${NC}: $test_name (Expected: $expected, Got: $actual)"
        TESTS_FAILED=$((TESTS_FAILED + 1))
    fi
}

# Function to check response contains text
assert_contains() {
    local text=$1
    local response=$2
    local test_name=$3
    
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    
    if echo "$response" | grep -q "$text"; then
        echo -e "${GREEN}✓ PASS${NC}: $test_name (Contains: '$text')"
        TESTS_PASSED=$((TESTS_PASSED + 1))
    else
        echo -e "${RED}✗ FAIL${NC}: $test_name (Should contain: '$text')"
        TESTS_FAILED=$((TESTS_FAILED + 1))
    fi
}

echo -e "${YELLOW}"
echo "╔══════════════════════════════════════════════════════════════╗"
echo "║   CUSTOMIZATION VALIDATION TEST SUITE                        ║"
echo "║   Testing all scenarios for customization ID validation      ║"
echo "╚══════════════════════════════════════════════════════════════╝"
echo -e "${NC}"

# Wait for services
echo "Waiting for services to be ready..."
sleep 2

# ============================================================================
# SCENARIO 1: Default Tenant (NO customizations configured)
# ============================================================================

print_test "1.1" "Default Tenant WITHOUT Customization ID (SHOULD SUCCEED)"
response=$(curl -s -w "\n%{http_code}" -H "X-Tenant-ID: default-tenant" "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
body=$(echo "$response" | head -n -1)
assert_status 200 "$status" "Request without customization ID to default tenant"
echo "Response: $body"

print_test "1.2" "Default Tenant WITH Customization ID (SHOULD FAIL)"
response=$(curl -s -w "\n%{http_code}" -H "X-Tenant-ID: default-tenant" -H "X-Customization-ID: CUST-001" "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
body=$(echo "$response" | head -n -1)
assert_status 400 "$status" "Request with customization ID to tenant without customizations"
assert_contains "CUSTOMIZATION_NOT_SUPPORTED" "$body" "Error code check"
echo "Response: $body"

# ============================================================================
# SCENARIO 2: Custom Tenant (HAS customizations configured)
# ============================================================================

print_test "2.1" "Custom Tenant WITHOUT Customization ID (SHOULD FAIL)"
response=$(curl -s -w "\n%{http_code}" -H "X-Tenant-ID: custom-tenant" "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
body=$(echo "$response" | head -n -1)
assert_status 400 "$status" "Request without customization ID to custom tenant"
assert_contains "CUSTOMIZATION_ID_REQUIRED" "$body" "Error code check"
echo "Response: $body"

print_test "2.2" "Custom Tenant WITH VALID Customization ID (SHOULD SUCCEED)"
response=$(curl -s -w "\n%{http_code}" -H "X-Tenant-ID: custom-tenant" -H "X-Customization-ID: CUST-001" "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
body=$(echo "$response" | head -n -1)
assert_status 200 "$status" "Request with valid customization ID"
echo "Response: $body"

print_test "2.3" "Custom Tenant WITH INVALID Customization ID (SHOULD FAIL)"
response=$(curl -s -w "\n%{http_code}" -H "X-Tenant-ID: custom-tenant" -H "X-Customization-ID: INVALID-999" "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
body=$(echo "$response" | head -n -1)
assert_status 401 "$status" "Request with invalid customization ID"
assert_contains "INVALID_CUSTOMIZATION_ID" "$body" "Error code check"
echo "Response: $body"

# ============================================================================
# SCENARIO 3: Multiple Valid Customization IDs
# ============================================================================

print_test "3.1" "Custom Tenant - Test Multiple Valid Customization IDs"
for cust_id in "CUST-001" "CUST-002" "CUST-003" "CUST-999"; do
    echo -e "\n  Testing: $cust_id"
    response=$(curl -s -w "\n%{http_code}" -H "X-Tenant-ID: custom-tenant" -H "X-Customization-ID: $cust_id" "$API_BASE/proxy/users")
    status=$(echo "$response" | tail -n 1)
    assert_status 200 "$status" "  Customization ID: $cust_id"
done

# ============================================================================
# SCENARIO 4: Edge Cases
# ============================================================================

print_test "4.1" "Missing Tenant ID (SHOULD FAIL - handled by tenant context middleware)"
response=$(curl -s -w "\n%{http_code}" "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
body=$(echo "$response" | head -n -1)
# This will fail at tenant context middleware before customization validation
echo "Status: $status"
echo "Response: $body"

print_test "4.2" "Empty Customization ID Header"
response=$(curl -s -w "\n%{http_code}" -H "X-Tenant-ID: custom-tenant" -H "X-Customization-ID: " "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
body=$(echo "$response" | head -n -1)
assert_status 400 "$status" "Empty customization ID should be treated as missing"
echo "Response: $body"

print_test "4.3" "Case Sensitivity Test"
response=$(curl -s -w "\n%{http_code}" -H "X-Tenant-ID: custom-tenant" -H "X-Customization-ID: cust-001" "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
body=$(echo "$response" | head -n -1)
# Should fail because IDs are case-sensitive
assert_status 401 "$status" "Lowercase customization ID should fail (case-sensitive)"
echo "Response: $body"

# ============================================================================
# SCENARIO 5: Different HTTP Methods
# ============================================================================

print_test "5.1" "POST Request - Default Tenant Without Customization"
response=$(curl -s -w "\n%{http_code}" -X POST -H "X-Tenant-ID: default-tenant" -H "Content-Type: application/json" -d '{"name":"test"}' "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
assert_status 200 "$status" "POST to default tenant without customization ID"

print_test "5.2" "POST Request - Custom Tenant With Valid Customization"
response=$(curl -s -w "\n%{http_code}" -X POST -H "X-Tenant-ID: custom-tenant" -H "X-Customization-ID: CUST-001" -H "Content-Type: application/json" -d '{"name":"test"}' "$API_BASE/proxy/users")
status=$(echo "$response" | tail -n 1)
assert_status 200 "$status" "POST to custom tenant with valid customization ID"

print_test "5.3" "PUT Request - Custom Tenant Without Customization (SHOULD FAIL)"
response=$(curl -s -w "\n%{http_code}" -X PUT -H "X-Tenant-ID: custom-tenant" -H "Content-Type: application/json" -d '{"name":"test"}' "$API_BASE/proxy/users/1")
status=$(echo "$response" | tail -n 1)
assert_status 400 "$status" "PUT to custom tenant without customization ID"

# ============================================================================
# Test Summary
# ============================================================================

echo -e "\n${YELLOW}"
echo "╔══════════════════════════════════════════════════════════════╗"
echo "║                      TEST SUMMARY                            ║"
echo "╚══════════════════════════════════════════════════════════════╝"
echo -e "${NC}"

echo -e "Total Tests:  ${BLUE}$TOTAL_TESTS${NC}"
echo -e "Passed:       ${GREEN}$TESTS_PASSED${NC}"
echo -e "Failed:       ${RED}$TESTS_FAILED${NC}"

if [ $TESTS_FAILED -eq 0 ]; then
    echo -e "\n${GREEN}✓ ALL TESTS PASSED!${NC}"
    exit 0
else
    echo -e "\n${RED}✗ SOME TESTS FAILED${NC}"
    exit 1
fi
