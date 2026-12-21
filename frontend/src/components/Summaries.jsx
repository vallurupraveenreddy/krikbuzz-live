import { useEffect, useState } from 'react'
import api from '../services/api'

export default function Summaries({ tick }) {
  const [list, setList] = useState(null)
  useEffect(() => { api.get('/api/matches/demo/summaries').then((r) => setList(r.data)).catch(() => setList([])) }, [tick])
  if (!list) return <div className="skeleton h-24" />
  if (!list.length) return <section className="card"><h2 className="text-lg font-bold">Innings summary</h2><p className="text-white/50">The summary appears when an innings ends.</p></section>
  const s = list[0]
  return (
    <section className="card" aria-label="Innings summary">
      <h2 className="text-lg font-bold">Innings {((s.inningsNo - 1) % 2) + 1} summary <span className="text-xs font-normal text-white/40">({s.source === 'AI' ? 'AI written' : 'auto-generated'})</span></h2>
      <ol className="mt-2 list-decimal space-y-1 pl-5 text-sm">{s.highlights.map((h, i) => <li key={i}>{h}</li>)}</ol>
    </section>
  )
}
