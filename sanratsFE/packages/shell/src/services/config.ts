// API Configuration
// Toggle this flag to switch between mock and real API
// 
// TO TEST MIDDLEWARE INTEGRATION:
// 1. Start Docker containers: docker compose -f docker-compose.test.yml up -d
// 2. Start middleware: go run ./cmd/server
// 3. Set USE_MOCK_API = false below
// 4. Restart frontend: npm run dev
//
export const USE_MOCK_API = true; // Set to false when middleware is running

export const API_CONFIG = {
  baseURL: 'http://localhost:8080/api/v1',
  timeout: 10000,
  headers: {
    'Content-Type': 'application/json',
  },
};

export const GATEWAY_CONFIG = {
  enabled: true,
  url: 'http://localhost:8080/api/v1/proxy',
};
