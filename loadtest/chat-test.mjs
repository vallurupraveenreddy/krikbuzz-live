const A = 'http://localhost:8080';
const B = 'http://localhost:8081';
const path = '/api/matches/demo/chat';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const marker = `ChatTest-${Date.now()}`;

let passed = 0, failed = 0;
const sockets = [];
const events = [[], []];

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

async function signup(suffix) {
    const r = await api(A, '/api/auth/signup', 'POST', {
        name: `Chat Fan ${suffix}`,
        email: `${marker}-${suffix}@example.com`,
        password: 'TestFan12345'
    });

    if (r.status !== 201) throw Error('Signup failed');
    return r.data.token;
}

async function connect(port, index) {
    return new Promise((resolve, reject) => {
        const ws = new WebSocket(
            `ws://localhost:${port}/ws?matchId=demo&since=0`
        );

        sockets.push(ws);

        ws.onopen = resolve;
        ws.onerror = reject;

        ws.onmessage = m => {
            const e = JSON.parse(m.data);
            if (e.type === 'chat') events[index].push(e);
        };
    });
}

async function main() {
    console.log('===== CHAT RUNTIME TEST =====');

    const token = await signup('main');
    const rateToken = await signup('rate');
    check('Fan registration', !!token && !!rateToken);

    const send = (base, message, t = token) =>
        api(base, path, 'POST', {message}, t);

    let r = await send(A, 'Hello', null);
    check('Guest messaging rejected', r.status === 401, r.status);

    r = await send(A, '');
    check('Empty message rejected', r.status === 400, r.status);

    r = await send(A, '   ');
    check('Whitespace message rejected', r.status === 400, r.status);

    r = await send(A, 'a'.repeat(301));
    check('Oversized message rejected', r.status === 400, r.status);

    await Promise.all([connect(8080, 0), connect(8081, 1)]);
    check('WebSocket clients connected to both instances', true);

    const message = `${marker} Great cricket match!`;

    r = await send(A, message);
    check('Valid message accepted', r.status === 201, r.status);

    const id = r.data.id;

    for (let i = 0; i < 50; i++) {
        if (events.every(list => list.some(e => e.id === id))) break;
        await sleep(100);
    }

    check('Broadcast received on instance 8080',
        events[0].some(e => e.id === id));

    check('Broadcast received on instance 8081',
        events[1].some(e => e.id === id));

    check('No duplicate chat broadcasts',
        events.every(list => list.filter(e => e.id === id).length === 1));

    const history = await api(B, path);

    check('Chat history accessible', history.status === 200);

    check('Message persisted across instances',
        history.data.messages?.some(m =>
            m.id === id && m.message === message));

    r = await send(B, `<b>${marker} Clean message</b>`);

    check('HTML sanitization',
        r.status === 201 &&
        r.data.message === `${marker} Clean message`);

    r = await send(A, 'you are a bitch');

    check('Abusive message blocked', r.status === 422, r.status);

    await sleep(500);

    check('Blocked message not broadcast',
        events.every(list => !list.some(e =>
            e.message === 'you are a bitch')));

    console.log('\nTesting distributed concurrent rate limiting...');

    const results = await Promise.all(
        Array.from({length: 10}, (_, i) =>
            send(i % 2 ? A : B,
                `${marker} Rate message ${i}`, rateToken))
    );

    const counts = {};
    for (const x of results)
        counts[x.status] = (counts[x.status] || 0) + 1;

    console.log('HTTP status distribution:', counts);

    check('Exactly five messages accepted', counts[201] === 5);
    check('Exactly five requests rate limited', counts[429] === 5);

    r = await send(B, `${marker} Extra attempt`, rateToken);
    check('Additional attempt rejected', r.status === 429, r.status);

    console.log('\nWaiting 11 seconds for rate limit recovery...');
    await sleep(11000);

    r = await send(B, `${marker} Recovery message`, rateToken);
    check('Messaging restored after expiry', r.status === 201, r.status);
}

try {
    await main();
} catch (e) {
    failed++;
    console.log('TEST ERROR:', e.message || e);
}

console.log('\n===== FINAL CHAT RESULTS =====');
console.log('Passed:', passed);
console.log('Failed:', failed);
console.log('FINAL RESULT:', failed === 0 ? 'PASS' : 'FAIL');

sockets.forEach(ws => ws.close());
process.exit(failed === 0 ? 0 : 1);
