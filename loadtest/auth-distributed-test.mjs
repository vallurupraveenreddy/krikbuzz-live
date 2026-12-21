const A = "http://localhost:8080";
const B = "http://localhost:8081";

let passed = 0, failed = 0;

function check(name, ok) {
    console.log(`${ok ? "PASS" : "FAIL"}: ${name}`);
    ok ? passed++ : failed++;
}

async function req(base, path, method = "GET", body, token) {
    const headers = {"Content-Type": "application/json"};
    if (token) headers.Authorization = `Bearer ${token}`;

    const r = await fetch(base + path, {
        method,
        headers,
        body: body ? JSON.stringify(body) : undefined
    });

    const text = await r.text();
    let data;
    try { data = JSON.parse(text); }
    catch { data = text; }

    return {status: r.status, data};
}

const email = `auth-test-${Date.now()}@example.com`;
const password = "TestSecure123!";

const signup = await req(A, "/api/auth/signup", "POST", {
    name: "Auth Test",
    email,
    password,
    role: "ADMIN"
});

check("Signup on backend 1",
    [200, 201].includes(signup.status));

const login = await req(B, "/api/auth/login", "POST", {
    email, password
});

check("Login on backend 2", login.status === 200);

const token = login.data.token;

if (!token) {
    console.log("FAIL: No JWT returned");
    process.exit(1);
}

const me1 = await req(A, "/api/users/me", "GET", null, token);
const me2 = await req(B, "/api/users/me", "GET", null, token);

check("JWT accepted on backend 1", me1.status === 200);
check("JWT accepted on backend 2", me2.status === 200);
check("Signup cannot create administrator",
    me1.data.role === "FAN");

const logout = await req(A, "/api/auth/logout", "POST", null, token);

check("Logout on backend 1",
    [200, 204].includes(logout.status));

check("Revoked JWT rejected on backend 1",
    (await req(A, "/api/users/me", "GET", null, token)).status === 401);

check("Revoked JWT rejected on backend 2",
    (await req(B, "/api/users/me", "GET", null, token)).status === 401);

check("Invalid JWT rejected",
    (await req(B, "/api/users/me", "GET", null, "invalid-token")).status === 401);

check("Unauthenticated request rejected",
    (await req(A, "/api/users/me")).status === 401);

console.log(`\nRESULT: ${passed} passed, ${failed} failed`);
process.exitCode = failed ? 1 : 0;
