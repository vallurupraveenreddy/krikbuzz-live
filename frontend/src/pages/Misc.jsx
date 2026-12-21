import { useEffect, useState } from 'react'
import api, { errMsg } from '../services/api'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'
import { Navigate } from 'react-router-dom'

export function Players() {
  const [s, setS] = useState(null)
  useEffect(() => { api.get('/api/matches/demo/stats').then((r) => setS(r.data)).catch(() => setS({ batters: [], bowlers: [] })) }, [])
  if (!s) return <div className="skeleton h-40" />
  return (
    <div className="grid gap-4 md:grid-cols-2">
      <section className="card"><h2 className="mb-2 text-lg font-bold">Batters (current innings)</h2>
        <table className="w-full text-sm"><thead className="text-left text-white/50"><tr><th>Name</th><th>R</th><th>B</th><th>4s</th><th>6s</th></tr></thead>
          <tbody>{s.batters.map((b) => <tr key={b.name} className="border-t border-white/10"><td>{b.name}</td><td className="font-bold">{b.runs}</td><td>{b.balls}</td><td>{b.fours}</td><td>{b.sixes}</td></tr>)}</tbody></table></section>
      <section className="card"><h2 className="mb-2 text-lg font-bold">Bowlers</h2>
        <table className="w-full text-sm"><thead className="text-left text-white/50"><tr><th>Name</th><th>Balls</th><th>Runs</th><th>Wkts</th></tr></thead>
          <tbody>{s.bowlers.map((b) => <tr key={b.name} className="border-t border-white/10"><td>{b.name}</td><td>{b.balls}</td><td>{b.runs}</td><td className="font-bold">{b.wickets}</td></tr>)}</tbody></table></section>
    </div>
  )
}

export function History() {
  const [list, setList] = useState(null)
  useEffect(() => { api.get('/api/matches/demo/summaries').then((r) => setList(r.data)).catch(() => setList([])) }, [])
  if (!list) return <div className="skeleton h-40" />
  return (
    <div className="space-y-3"><h1 className="text-2xl font-bold">Match history</h1>
      {list.length === 0 && <p className="text-white/50">No innings completed yet.</p>}
      {list.map((s) => (
        <section key={s.inningsNo} className="card"><h2 className="font-bold">Round {Math.floor((s.inningsNo - 1) / 2) + 1}, innings {((s.inningsNo - 1) % 2) + 1}</h2>
          <ol className="mt-1 list-decimal pl-5 text-sm">{s.highlights.map((h, i) => <li key={i}>{h}</li>)}</ol></section>
      ))}
    </div>
  )
}

export function Profile() {
  const { user } = useAuth()
  const [mine, setMine] = useState([])
  useEffect(() => { api.get('/api/matches/demo/predictions/mine').then((r) => setMine(r.data)).catch(() => {}) }, [])
  if (!user) return <Navigate to="/login" />
  const pts = mine.reduce((a, p) => a + (p.points || 0), 0)
  return (
    <div className="card max-w-md space-y-2"><h1 className="text-2xl font-bold">{user.name}</h1>
      <p className="text-white/70">{user.email}</p><p>Role: <b>{user.role}</b></p>
      <p>Predictions: {mine.length} &middot; Points (recent): {pts}</p></div>
  )
}

export function Admin() {
  const { user } = useAuth()
  const toast = useToast()
  const [o, setO] = useState(null)
  const load = () => api.get('/api/admin/overview').then((r) => setO(r.data)).catch((e) => toast(errMsg(e), 'error'))
  useEffect(() => { if (user?.role === 'ADMIN') load() }, [user]) // eslint-disable-line
  if (user?.role !== 'ADMIN') return <Navigate to="/" />
  const sim = async (n) => { try { await api.post('/api/matches/demo/simulate', { balls: n }); toast(`Generated ${n} ball(s)`, 'success'); load() } catch (e) { toast(errMsg(e), 'error') } }
  return (
    <div className="space-y-4"><h1 className="text-2xl font-bold">Admin dashboard</h1>
      {o ? <div className="grid grid-cols-2 gap-3 sm:grid-cols-5">{Object.entries(o).map(([k, v]) => <div key={k} className="card"><div className="text-xs text-white/50">{k}</div><div className="text-2xl font-bold">{v}</div></div>)}</div> : <div className="skeleton h-20" />}
      <div className="card"><h2 className="mb-2 font-bold">Manual simulation</h2>
        <div className="flex gap-2"><button className="btn" onClick={() => sim(1)}>+1 ball</button><button className="btn-ghost" onClick={() => sim(6)}>+1 over</button></div></div>
    </div>
  )
}
