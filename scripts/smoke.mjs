/**
 * End-to-end smoke test of the walking skeleton against a running instance.
 * Exercises the real cookie + CSRF flow exactly as the SPA will.
 */
const BASE = "http://localhost:8080/api/v1";

let cookies = new Map();

function cookieHeader() {
  return [...cookies.entries()].map(([k, v]) => `${k}=${v}`).join("; ");
}

function captureCookies(res) {
  const raw = res.headers.getSetCookie ? res.headers.getSetCookie() : [];
  for (const c of raw) {
    const [pair] = c.split(";");
    const idx = pair.indexOf("=");
    if (idx > 0) cookies.set(pair.slice(0, idx).trim(), pair.slice(idx + 1).trim());
  }
}

async function call(method, path, body, extraHeaders = {}) {
  const headers = { ...extraHeaders };
  if (cookies.size) headers["Cookie"] = cookieHeader();
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (method !== "GET" && cookies.has("XSRF-TOKEN")) {
    headers["X-XSRF-TOKEN"] = cookies.get("XSRF-TOKEN");
  }
  const res = await fetch(BASE + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
    redirect: "manual",
  });
  captureCookies(res);
  const text = await res.text();
  let json = null;
  try {
    json = text ? JSON.parse(text) : null;
  } catch {
    /* not json */
  }
  return { status: res.status, json, text, headers: res.headers };
}

const results = [];
function check(name, ok, detail = "") {
  results.push({ name, ok, detail });
  console.log(`${ok ? "PASS" : "FAIL"}  ${name}${detail ? "  -> " + detail : ""}`);
}

(async () => {
  // 1. Health is public.
  let r = await call("GET", "/meta/health");
  check("health endpoint reachable", r.status === 200 && r.json?.status === "UP", `status=${r.status}`);

  // 2. CSRF is issued and readable.
  r = await call("GET", "/auth/csrf");
  check("csrf token issued", r.status === 200 && !!r.json?.token, `token=${r.json?.token?.slice(0, 8)}…`);
  check("csrf cookie readable", cookies.has("XSRF-TOKEN"));

  // 3. Unauthenticated /me is refused.
  r = await call("GET", "/auth/me");
  check("me requires auth", r.status === 401, `status=${r.status}`);

  // 4. Wrong password is refused uniformly.
  r = await call("POST", "/auth/login", { email: "admin@cargem.local", password: "wrong-password" });
  check("wrong password rejected", r.status === 401 && r.json?.code === "INVALID_CREDENTIALS", `status=${r.status} code=${r.json?.code}`);

  // 5. Unknown user gives the identical response.
  const unknown = await call("POST", "/auth/login", { email: "nobody@cargem.local", password: "wrong-password" });
  check(
    "unknown user indistinguishable",
    unknown.status === 401 && unknown.json?.code === "INVALID_CREDENTIALS",
    `status=${unknown.status} code=${unknown.json?.code}`,
  );

  // 6. CSRF is enforced on a state-changing request without the header.
  const noCsrf = await fetch(BASE + "/auth/login", {
    method: "POST",
    headers: { "Content-Type": "application/json", Cookie: cookieHeader() },
    body: JSON.stringify({ email: "admin@cargem.local", password: "change-me-in-production-1" }),
  });
  check("csrf enforced on login", noCsrf.status === 403, `status=${noCsrf.status}`);

  // 7. Correct credentials succeed.
  r = await call("POST", "/auth/login", {
    email: "admin@cargem.local",
    password: "change-me-in-production-1",
  });
  check("login succeeds", r.status === 200, `status=${r.status} ${r.text.slice(0, 120)}`);
  check("login returns 31 permissions", r.json?.permissions?.length === 31, `count=${r.json?.permissions?.length}`);
  check("login sets session cookie", cookies.has("cargem-session"), [...cookies.keys()].join(","));

  // 8. /me reflects the session.
  r = await call("GET", "/auth/me");
  check("me returns identity", r.status === 200 && r.json?.user?.email === "admin@cargem.local", `status=${r.status}`);
  check("me includes SYSTEM_ADMIN", r.json?.roles?.includes("SYSTEM_ADMIN"), JSON.stringify(r.json?.roles));

  // 9. Security headers present.
  const h = r.headers;
  check("csp header present", !!h.get("content-security-policy"));
  check("nosniff header present", h.get("x-content-type-options") === "nosniff");
  check("frame deny present", h.get("x-frame-options") === "DENY");

  // 10. Logout destroys the session.
  r = await call("POST", "/auth/logout");
  check("logout succeeds", r.status === 204, `status=${r.status}`);
  r = await call("GET", "/auth/me");
  check("me refused after logout", r.status === 401, `status=${r.status}`);

  const failed = results.filter((x) => !x.ok);
  console.log(`\n${results.length - failed.length}/${results.length} passed`);
  process.exit(failed.length ? 1 : 0);
})();
