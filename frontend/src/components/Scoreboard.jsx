import { Wifi, WifiOff, Radio } from 'lucide-react'

export function StatusPill({ status }) {
  const map = {
    live: ['bg-green-500/20 text-green-300', <Radio key="i" size={14} />, 'LIVE'],
    connecting: ['bg-yellow-500/20 text-yellow-300', <Wifi key="i" size={14} />, 'Connecting'],
    reconnecting: ['bg-yellow-500/20 text-yellow-300', <Wifi key="i" size={14} />, 'Reconnecting...'],
    offline: ['bg-red-500/20 text-red-300', <WifiOff key="i" size={14} />, 'Offline'],
  }
  const [cls, icon, label] = map[status] || map.connecting
  return <span className={`inline-flex items-center gap-1 rounded-full px-3 py-1 text-xs font-bold ${cls}`} aria-label={`Connection ${label}`}>{icon}{label}</span>
}

const Badge = ({ short }) => (
  <div className="grid h-12 w-12 place-items-center rounded-full bg-pitch/20 text-sm font-extrabold text-pitch ring-1 ring-pitch/40">{short}</div>
)

export default function Scoreboard({ s, stale }) {
  if (!s) return <div className="card space-y-3"><div className="skeleton h-8 w-1/2" /><div className="skeleton h-16 w-full" /><div className="skeleton h-6 w-2/3" /></div>
  const dot = (t, i) => (
    <span key={i} className={`grid h-8 w-8 place-items-center rounded-full text-xs font-bold ${t === 'W' ? 'bg-red-500' : t === '4' ? 'bg-blue-500' : t === '6' ? 'bg-pitch text-navy-950' : t.startsWith('W') || t.startsWith('N') ? 'bg-yellow-500 text-navy-950' : 'bg-white/10'}`}>{t}</span>
  )
  return (
    <section className="card" aria-label="Live scoreboard">
      <div className="flex items-center justify-between text-sm text-white/60">
        <span>Innings {s.innings} &middot; Round {s.round}</span>
        <span>{stale ? 'Last known score (offline)' : s.statusText}</span>
      </div>
      <div className="mt-3 flex items-center gap-4">
        <Badge short={s.battingShort} />
        <div>
          <div className="text-sm text-white/70">{s.battingTeam}</div>
          <div className="text-5xl font-black tracking-tight">{s.runs}<span className="text-white/50">/{s.wickets}</span>
            <span className="ml-3 text-xl font-semibold text-white/70">({s.overs}/{s.maxOvers})</span></div>
        </div>
        <div className="ml-auto text-right text-sm"><div className="text-white/50">vs</div><div className="font-semibold">{s.battingShort === s.teamAShort ? s.teamB : s.teamA}</div></div>
      </div>
      <dl className="mt-4 grid grid-cols-2 gap-3 text-sm sm:grid-cols-4">
        <div><dt className="text-white/50">CRR</dt><dd className="text-lg font-bold">{s.runRate}</dd></div>
        <div><dt className="text-white/50">Target</dt><dd className="text-lg font-bold">{s.target ?? '-'}</dd></div>
        <div><dt className="text-white/50">RRR</dt><dd className="text-lg font-bold">{s.requiredRate ?? '-'}</dd></div>
        <div><dt className="text-white/50">Need</dt><dd className="text-lg font-bold">{s.target ? `${s.remainingRuns} off ${s.remainingBalls}` : '-'}</dd></div>
      </dl>
      <div className="mt-4 grid gap-2 text-sm sm:grid-cols-2">
        <div className="rounded-lg bg-white/5 p-3"><div className="text-white/50">Batting</div>
          <div className="font-semibold">{s.striker}* <span className="text-white/60">{s.strikerRuns} ({s.strikerBalls})</span></div>
          <div>{s.nonStriker} <span className="text-white/60">{s.nonStrikerRuns} ({s.nonStrikerBalls})</span></div></div>
        <div className="rounded-lg bg-white/5 p-3"><div className="text-white/50">Bowler</div><div className="font-semibold">{s.bowler}</div>
          <div className="text-white/60">Partnership {s.partnershipRuns} ({s.partnershipBalls})</div></div>
      </div>
      <div className="mt-3 flex items-center gap-2" aria-label="Last six balls"><span className="text-xs text-white/50">This over</span>{s.lastSix.map(dot)}</div>
      {s.recentWickets.length > 0 && <p className="mt-3 text-xs text-red-300">Recent wickets: {s.recentWickets.join(' | ')}</p>}
    </section>
  )
}
