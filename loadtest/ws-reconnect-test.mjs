const BASE_A = process.env.BASE_A || 'http://localhost:8080';
const BASE_B = process.env.BASE_B || (process.env.BASE_A ? BASE_A : 'http://localhost:8081');
const wsBase = port => (port === 8080 ? BASE_A : BASE_B).replace(/^http/, 'ws');

const N = 50;
const clients = [];
let duplicates = 0, gaps = 0, errors = 0;
let connections = 0, replayed = 0;

async function latest() {
    const data = await fetch(
        `${BASE_A}/api/matches`
    ).then(r => r.json());
    return data.find(m => m.id === 'demo').lastSeq;
}

const start = await latest();

function connect(c) {
    const port = c.port;
    c.ws = new WebSocket(
        `${wsBase(port)}/ws?matchId=demo&since=${c.last}`
    );

    c.ws.onopen = () => connections++;
    c.ws.onerror = () => errors++;

    c.ws.onmessage = m => {
        const e = JSON.parse(m.data);
        if (e.type !== 'ball') return;

        if (e.seq <= c.last) {
            duplicates++;
            return;
        }

        if (e.seq !== c.last + 1) gaps++;

        if (c.reconnect && e.seq <= c.replayUntil)
            replayed++;

        c.last = e.seq;
        c.seqs.push(e.seq);
    };
}

for (let i = 0; i < N; i++) {
    const c = {
        id: i,
        port: i % 2 ? 8081 : 8080,
        last: start,
        seqs: [],
        reconnect: false
    };
    clients.push(c);
    connect(c);
}

console.log('Starting sequence:', start);
console.log('Connecting 50 clients...');

setTimeout(() => {
    console.log('Disconnecting 25 clients...');
    clients.filter(c => c.id % 2).forEach(c => {
        c.ws.close();
    });
}, 15000);

setTimeout(async () => {
    const end = await latest();
    console.log('Reconnecting 25 clients to primary backend...');
    clients.filter(c => c.id % 2).forEach(c => {
        c.reconnect = true;
        c.replayUntil = end;
        c.port = 8080;
        connect(c);
    });
}, 30000);

setTimeout(() => {
    const end = Math.min(...clients.map(c => c.last));
    const expected = end - start;

    const consistent = clients.every(c =>
        c.seqs.filter(s => s <= end).length === expected
    );

    const active = clients.filter(c =>
        c.ws.readyState === WebSocket.OPEN
    ).length;

    console.log('\n===== RECONNECTION RESULTS =====');
    console.log('Active clients:', active, '/', N);
    console.log('Successful connections:', connections);
    console.log('Common deliveries:', expected);
    console.log('Replayed messages:', replayed);
    console.log('Duplicate events:', duplicates);
    console.log('Sequence gaps:', gaps);
    console.log('Connection errors:', errors);
    console.log('Consistent sequences:', consistent);

    const pass = active === N &&
        connections === 75 &&
        expected > 0 &&
        replayed > 0 &&
        consistent &&
        duplicates === 0 &&
        gaps === 0 &&
        errors === 0;

    console.log('FINAL RESULT:', pass ? 'PASS' : 'FAIL');

    clients.forEach(c => c.ws.close());
    process.exit(pass ? 0 : 1);
}, 60000);
