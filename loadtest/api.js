// Load test for the backend API, run with k6 (https://grafana.com/docs/k6/).
//
// One test user logs in once (setup), then every virtual user shares that session and does what
// a person using the app does: load their profile, the notes list, the products, the unread
// count, and write a note (deleted again, so nothing is left behind).
//
//   PROFILE=smoke  1 user for 30 seconds: does everything still answer? (CI runs this)
//   PROFILE=load   up to VUS users (default 20) for about 5 minutes: how fast under load?
//
// Every call counts against the per-user rate limit (600 a minute), so for PROFILE=load turn it
// off on the environment under test (RATE_LIMITS_ENABLED=false). Calls that get 429 are counted
// in "rate_limited", and the run fails if there are any.
//
// Environment: BASE_URL (default http://localhost:8080), EMAIL and PASSWORD of the test user
// (default: the local demo user), PROFILE, VUS.

import { check, fail, group, sleep } from "k6";
import http from "k6/http";
import { Counter } from "k6/metrics";

const BASE_URL = (__ENV.BASE_URL || "http://localhost:8080").replace(/\/$/, "");
const EMAIL = __ENV.EMAIL || "user@example.com";
const PASSWORD = __ENV.PASSWORD || "user-password";
const PROFILE = __ENV.PROFILE || "smoke";
const VUS = Number(__ENV.VUS || 20);

const profiles = {
  smoke: { vus: 1, duration: "30s" },
  load: {
    stages: [
      { duration: "1m", target: VUS }, // ramp up
      { duration: "3m", target: VUS }, // hold
      { duration: "30s", target: 0 }, // ramp down
    ],
  },
};
if (!profiles[PROFILE]) {
  throw new Error(
    `PROFILE must be one of: ${Object.keys(profiles).join(", ")}`,
  );
}

export const options = {
  ...profiles[PROFILE],
  thresholds: {
    http_req_failed: ["rate<0.01"], // under 1% errors
    http_req_duration: ["p(95)<500"], // 95% of calls answer within half a second
    checks: ["rate>0.99"],
    rate_limited: ["count==0"],
  },
};

const rateLimited = new Counter("rate_limited");

const json = { headers: { "Content-Type": "application/json" } };

/** Logs in once and hands the session cookies to every virtual user. */
export function setup() {
  http.get(`${BASE_URL}/api/auth/csrf`);
  const res = http.post(
    `${BASE_URL}/api/auth/login`,
    JSON.stringify({ email: EMAIL, password: PASSWORD }),
    withCsrf(json),
  );
  if (res.status !== 200) {
    fail(`login as ${EMAIL} failed: ${res.status} ${res.body}`);
  }
  return http.cookieJar().cookiesForURL(BASE_URL);
}

export default function (cookies) {
  // k6 empties the cookie jar before each iteration, so put the session back every time.
  const jar = http.cookieJar();
  for (const [name, values] of Object.entries(cookies)) {
    jar.set(BASE_URL, name, values[0]);
  }

  group("browse", () => {
    expectOk(
      http.get(`${BASE_URL}/api/auth/me`, { tags: { name: "me" } }),
      200,
    );
    expectOk(
      http.get(`${BASE_URL}/api/notes?size=20`, { tags: { name: "notes" } }),
      200,
    );
    expectOk(
      http.get(`${BASE_URL}/api/products`, { tags: { name: "products" } }),
      200,
    );
    expectOk(
      http.get(`${BASE_URL}/api/notifications/unread-count`, {
        tags: { name: "unread-count" },
      }),
      200,
    );
  });

  group("write a note", () => {
    const created = http.post(
      `${BASE_URL}/api/notes`,
      JSON.stringify({
        title: `k6 ${__VU}-${__ITER}`,
        body: "Written by the load test.",
      }),
      withCsrf({ ...json, tags: { name: "create-note" } }),
    );
    if (expectOk(created, 201)) {
      const id = created.json("id");
      expectOk(
        http.del(
          `${BASE_URL}/api/notes/${id}`,
          null,
          withCsrf({ tags: { name: "delete-note" } }),
        ),
        204,
      );
    }
  });

  sleep(1);
}

/** Adds the CSRF header Spring Security expects on writes (the XSRF-TOKEN cookie's value). */
function withCsrf(params) {
  const token = http.cookieJar().cookiesForURL(BASE_URL)["XSRF-TOKEN"];
  return {
    ...params,
    headers: {
      ...(params.headers || {}),
      "X-XSRF-TOKEN": token ? token[0] : "",
    },
  };
}

function expectOk(res, status) {
  if (res.status === 429) {
    rateLimited.add(1);
  }
  return check(res, { [`status ${status}`]: (r) => r.status === status });
}
