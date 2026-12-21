const A = 'http://localhost:8080';
const B = 'http://localhost:8081';
const path = '/api/matches/demo';
let passed = 0, failed = 0;

const sleep = ms => new Promise(r => setTimeout(r, ms));

async function api(base, url, method = 'GET', body, token) {
    const headers = {'Content-Type': 'application/json'};
    if (token) headers.Authorization = `Bearer ${token}`;

    const r = await fetch(base + url, {
        method, headers,
        body: body === undefined ? undefined : JSON.stringify(body)
    });

    const text = await r.text();
    let data;
    try { data = JSON.parse(text); }
    catch { data = text; }

    return {status: r.status, data};
}

function check(name, ok, detail = '') {
    if (ok) passed++;
    else failed++;
    console.log(`${ok ? 'PASS' : 'FAIL'}: ${name}`, detail);
}

async function state() {
    return (await api(A, path + '/state')).data;
}

async function main() {
    console.log('===== PREDICTION TEST =====');

    const signup = await api(A, '/api/auth/signup', 'POST', {
        name: 'Prediction Test Fan',
        email: `prediction${Date.now()}@example.com`,
        password: 'TestFan12345'
    });

    check('Fan registration', signup.status === 201);
    if (signup.status !== 201) throw Error('Signup failed');

    const token = signup.data.token;
    const userId = signup.data.user.id;

    check('Registered role is FAN', signup.data.user.role === 'FAN');

    const admin = await api(A, '/api/auth/login', 'POST', {
        email: process.env.ADMIN_EMAIL || 'admin@krikbuzz.com',
        password: process.env.ADMIN_PASSWORD || 'ChangeMe12345'
    });

    check('Admin authentication', admin.status === 200);
    if (admin.status !== 200) throw Error('Admin login failed');

    const predict = (base, body, t = token) =>
        api(base, path + '/predictions', 'POST', body, t);

    let r = await predict(A, {bucket: '0-5'}, null);
    check('Guest prediction rejected', r.status === 401, r.status);

    r = await predict(A, {bucket: '0-5'}, admin.data.token);
    check('Admin prediction rejected', r.status === 403, r.status);

    r = await predict(A, {bucket: 'INVALID'});
    check('Invalid bucket rejected', r.status === 400, r.status);

    r = await api(A, path + '/simulate', 'POST', {balls: 1}, token);
    check('Fan cannot control simulator', r.status === 403, r.status);

    console.log('\nWaiting for an open prediction window...');

    let s;
    const deadline = Date.now() + 120000;

    while (Date.now() < deadline) {
        s = await state();
        if (s.predictionOpen &&
            s.upcomingOver > 0 &&
            s.upcomingOver < s.maxOvers) break;
        await sleep(500);
    }

    if (!s.predictionOpen || s.upcomingOver <= 0 ||
        s.upcomingOver >= s.maxOvers)
        throw Error('No suitable prediction window');

    const innings = s.inningsNo;
    const over = s.upcomingOver;

    console.log('Target innings:', innings, 'over:', over);

    r = await predict(A, {
        inningsNo: innings,
        overNo: over - 1,
        bucket: '0-5'
    });

    check('Started over rejected', r.status === 423, r.status);

    r = await predict(A, {
        inningsNo: innings + 100,
        overNo: 0,
        bucket: '0-5'
    });

    check('Future innings rejected', r.status === 400, r.status);

    console.log('\nSubmitting 20 concurrent predictions...');

    const body = {
        inningsNo: innings,
        overNo: over,
        bucket: '6-10'
    };

    const results = await Promise.all(
        Array.from({length: 20}, (_, i) =>
            predict(i % 2 ? A : B, body))
    );

    const counts = {};
    for (const x of results)
        counts[x.status] = (counts[x.status] || 0) + 1;

    console.log('HTTP status distribution:', counts);

    check('Exactly one prediction accepted', counts[201] === 1);
    check('19 duplicate requests rejected', counts[409] === 19);

    const mine = await api(B, path + '/predictions/mine',
        'GET', undefined, token);

    const saved = mine.data.filter(p =>
        p.inningsNo === innings && p.overNo === over);

    check('Exactly one prediction persisted', saved.length === 1);

    console.log('\nWaiting for automatic scoring...');

    let scored;
    const scoringDeadline = Date.now() + 180000;

    while (Date.now() < scoringDeadline) {
        const m = await api(A, path + '/predictions/mine',
            'GET', undefined, token);

        scored = m.data.find(p =>
            p.inningsNo === innings &&
            p.overNo === over &&
            p.points !== null);

        if (scored) break;
        await sleep(2000);
    }

    check('Automatic prediction scoring', !!scored);

    if (scored) {
        const buckets = ['0-5', '6-10', '11+'];
        const actual = scored.actualRuns <= 5 ? 0 :
                       scored.actualRuns <= 10 ? 1 : 2;

        const diff = Math.abs(buckets.indexOf(scored.bucket) - actual);
        const expected = diff === 0 ? 10 : diff === 1 ? 3 : 0;

        console.log('Predicted bucket:', scored.bucket);
        console.log('Actual runs:', scored.actualRuns);
        console.log('Expected points:', expected);
        console.log('Awarded points:', scored.points);

        check('Correct scoring calculation', scored.points === expected);

        const lb = await api(B, path + '/leaderboard');
        const entry = lb.data.leaderboard.find(u => u.userId === userId);

        check('Fan appears in leaderboard', !!entry);

        if (entry) {
            check('Correct leaderboard points', entry.points === expected);
            check('Correct scored count', entry.scored === 1);
            check('Correct leaderboard accuracy',
                entry.accuracy === (expected === 10 ? 100 : 0));
        }
    }
}

try {
    await main();
} catch (e) {
    failed++;
    console.log('TEST ERROR:', e.message);
}

console.log('\n===== FINAL PREDICTION RESULTS =====');
console.log('Passed:', passed);
console.log('Failed:', failed);
console.log('FINAL RESULT:', failed === 0 ? 'PASS' : 'FAIL');
process.exit(failed === 0 ? 0 : 1);
