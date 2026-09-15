import http from "k6/http";
import { check, sleep } from "k6";

const BASE = __ENV.BASE_URL || "http://localhost";

export const options = {
  vus: 5,
  duration: "30s",
};

export default function () {
  const health = http.get(`${BASE}/actuator/health`);
  check(health, { "health 200": (r) => r.status === 200 });
  sleep(1);
}
