import http from 'k6/http';
import { check, sleep } from 'k6';

/**
 * Kịch bản kiểm thử tải (Load Testing) cho các API công khai của VinaFly.
 * Chạy thử cục bộ:
 *   k6 run domestic-flight-booking-web-backend/scripts/load-test/k6-public-flights.js
 * Tùy biến thông số:
 *   k6 run -e BASE_URL=http://localhost:8080 -e VUS=30 -e DURATION=30s k6-public-flights.js
 *   k6 run -e BASE_URL=https://datvemaybaynd.me/ -e VUS=500 -e DURATION=30s k6-public-flights.js 
 */
const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  vus: Number(__ENV.VUS || 20),
  duration: __ENV.DURATION || '30s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500'],
  },
};

function tomorrowIsoDate() {
  const d = new Date(Date.now() + 24 * 60 * 60 * 1000);
  return d.toISOString().slice(0, 10);
}

export default function () {
  const airportsRes = http.get(`${BASE_URL}/api/public/airports?page=1&size=10`);
  check(airportsRes, {
    'airports status 200': (r) => r.status === 200,
    'airports code 1000': (r) => r.json('code') === 1000,
  });

  const airlinesRes = http.get(`${BASE_URL}/api/public/airlines?page=1&size=10`);
  check(airlinesRes, {
    'airlines status 200': (r) => r.status === 200,
    'airlines code 1000': (r) => r.json('code') === 1000,
  });

  const depDate = tomorrowIsoDate();
  const searchRes = http.get(
    `${BASE_URL}/api/public/flights/search?departure_airport_code=HAN&arrival_airport_code=SGN&departure_date=${depDate}&adults=1`
  );
  check(searchRes, {
    'flight search status 200': (r) => r.status === 200,
    'flight search code 1000': (r) => r.json('code') === 1000,
  });

  sleep(1);
}
