// 50 clients, half of them drop and reconnect with ?since=lastSeq. Every client must end up with the SAME
// contiguous seq list. Usage: node ws-load-test.mjs [wsBase] [seconds]   (Node 22+, built-in WebSocket)
const BASE = process.argv[2] || 'ws://localhost:8080'
const SECONDS = Number(process.argv[3] || 40)
const N = 50
const clients = Array.from({ length: N }, (_, i) => ({ id: i, seqs: [], last: 0, ws: null }))
let startSeq = null

function connect(c) {
  const ws = new WebSocket(`${c.id % 2 === 0 ? BASE : "ws://localhost:8081"}/ws?matchId=demo&since=${c.last}`)
  c.ws = ws
  ws.onmessage = (m) => {
    const e = JSON.parse(m.data)
    if (e.type !== 'ball') return
    if (startSeq === null) startSeq = e.seq
    if (e.seq > c.last) { c.seqs.push(e.seq); c.last = e.seq }
  }
}
clients.forEach((c) => connect(c))
// Half the clients drop for a few seconds, then reconnect and must replay what they missed
setTimeout(() => clients.filter((c) => c.id % 2).forEach((c) => c.ws.close()), 10000)
setTimeout(() => clients.filter((c) => c.id % 2).forEach((c) => connect(c)), 20000)

setTimeout(() => {
  const ref = clients[0].seqs
  let ok = ref.length > 0
  for (const c of clients) {
    const contiguous = c.seqs.every((s, i) => i === 0 || s === c.seqs[i - 1] + 1)
    const same = c.seqs.length === ref.length && c.seqs.every((s, i) => s === ref[i])
    if (!contiguous || !same) { ok = false; console.log(`client ${c.id} FAILED: ${c.seqs.length} balls, contiguous=${contiguous}, same=${same}`) }
  }
  console.log(ok ? `PASS: ${N} clients, ${ref.length} balls each, identical and gap-free` : 'FAIL')
  process.exit(ok ? 0 : 1)
}, SECONDS * 1000)
