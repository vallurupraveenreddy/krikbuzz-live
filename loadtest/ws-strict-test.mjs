const BASE_A = process.env.BASE_A || 'http://localhost:8080';
const BASE_B = process.env.BASE_B || (process.env.BASE_A ? BASE_A : 'http://localhost:8081');
const wsBase = port => (port === 8080 ? BASE_A : BASE_B).replace(/^http/, 'ws');

const N = 50;
const DURATION = 60000;
const matches = await fetch(`${BASE_A}/api/matches`).then(r => r.json());
const list = Array.isArray(matches) ? matches : matches.matches;
const start = list.find(m => m.id === 'demo').lastSeq;

let duplicates = 0, gaps = 0, errors = 0;
let late = 0, invalid = 0, opened = 0;
const latency = [];

const clients = Array.from({length: N}, (_, id) => ({
    id, last: start, seqs: [], ws: null
}));

for (const c of clients) {
    const port = c.id % 2 === 0 ? 8080 : 8081;
    c.ws = new WebSocket(
        `${wsBase(port)}/ws?matchId=demo&since=${start}`
    );

    c.ws.onopen = () => opened++;
    c.ws.onerror = () => errors++;

    c.ws.onmessage = m => {
        const e = JSON.parse(m.data);
        if (e.type !== 'ball') return;

        if (e.seq <= c.last) {
            duplicates++;
            return;
        }

        if (e.seq !== c.last + 1) gaps++;

        c.last = e.seq;
        c.seqs.push(e.seq);

        const ms = Date.now() - Date.parse(e.createdAt);

        if (!Number.isFinite(ms) || ms < 0) {
            invalid++;
            return;
        }

        latency.push(ms);
        if (ms > 1000) late++;
    };
}

console.log('Testing 50 clients against configured backend URLs...');
console.log('Starting sequence:', start);

setTimeout(() => {
    const end = Math.min(...clients.map(c => c.last));
    const expected = end - start;

    const same = clients.every(c =>
        c.seqs.filter(s => s <= end).length === expected
    );

    const avg = latency.reduce((a,b) => a+b,0) / latency.length;

    console.log('\n--- STRICT TEST RESULTS ---');
    console.log('Connected clients:', opened, '/', N);
    console.log('Common live balls:', expected);
    console.log('Received messages:', latency.length);
    console.log('Duplicate/old events:', duplicates);
    console.log('Sequence gaps:', gaps);
    console.log('Connection errors:', errors);
    console.log('Invalid timestamps:', invalid);
    console.log('Messages above 1 second:', late);
    console.log('Average latency:', avg.toFixed(2), 'ms');
    console.log('Maximum latency:', Math.max(...latency), 'ms');
    console.log('Consistent sequences:', same);

    const pass = opened === N && expected > 0 &&
        same && !duplicates && !gaps && !errors &&
        !invalid && !late &&
        clients.every(c => c.ws.readyState === WebSocket.OPEN);

    console.log('FINAL RESULT:', pass ? 'PASS' : 'FAIL');

    clients.forEach(c => c.ws.close());
    process.exit(pass ? 0 : 1);
}, DURATION);
