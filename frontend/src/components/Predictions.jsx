import { useEffect, useState, useCallback } from 'react'
import { Link } from 'react-router-dom'
import api, { errMsg } from '../services/api'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'

const BUCKETS = ['0-5', '6-10', '11+']

export default function Predictions({ state, tick, stale }) {
  const { user } = useAuth()
  const toast = useToast()
  const [mine, setMine] = useState([])
  const [busy, setBusy] = useState(false)
  const load = useCallback(async () => {
    if (user?.role !== 'FAN') return
    try { setMine((await api.get('/api/matches/demo/predictions/mine')).data) } catch { /* ignore */ }
  }, [user])
  useEffect(() => { load() }, [load, tick])

  if (!user) return <p className="text-white/70">Please <Link className="text-pitch underline" to="/login">log in</Link> to predict.</p>
  if (user.role !== 'FAN')
    return <p className="text-white/70">Predictions are available to fan accounts.</p>

  if (!state)
    return <p role="status">Loading prediction information...</p>

  if (stale)
    return <p role="status" className="text-white/70">Predictions will be available when live scores reconnect.</p>

  const over = state?.upcomingOver
  const current = mine.find((p) => state && p.inningsNo === state.inningsNo && p.overNo === over)
  const open = state?.predictionOpen

  const submit = async (bucket) => {
    setBusy(true)
    try { await api.post('/api/matches/demo/predictions', { inningsNo: state.inningsNo, overNo: over, bucket }); toast('Prediction locked in!', 'success'); await load() }
    catch (e) { toast(errMsg(e), 'error') }
    setBusy(false)
  }
  return (
    <div className="space-y-3">
      <div className="text-sm text-white/70">Predict runs in <b>over {open ? over + 1 : '-'}</b>. Locks when its first ball is bowled.</div>
      <div className="grid grid-cols-3 gap-2" role="group" aria-label="Prediction buckets">
        {BUCKETS.map((b) => (
          <button key={b} disabled={busy || !open || !!current} onClick={() => submit(b)} aria-pressed={current?.bucket === b}
            className={`rounded-xl border p-4 text-center text-lg font-bold transition focus:outline-none focus-visible:ring-2 focus-visible:ring-pitch ${current?.bucket === b ? 'border-pitch bg-pitch/20' : 'border-white/15 hover:bg-white/10'} disabled:opacity-50`}>{b}</button>
        ))}
      </div>
      <p className="text-xs text-white/60">{current ? `Submitted: ${current.bucket}. Waiting for the over to finish.` : open ? 'Pick a bucket: exact = 10 pts, adjacent = 3 pts.' : 'No upcoming over to predict.'}</p>
      <h3 className="pt-2 text-sm font-semibold">Your recent predictions</h3>
      {mine.length === 0 && <p className="text-xs text-white/50">None yet.</p>}
      <ul className="space-y-1 text-sm">
        {mine.slice(0, 6).map((p) => (
          <li key={p.id} className="flex justify-between rounded bg-white/5 px-2 py-1">
            <span>Inn {p.inningsNo} over {p.overNo + 1}: {p.bucket}</span>
            <span>{p.points == null ? 'pending' : `${p.actualRuns} runs, +${p.points} pts`}</span>
          </li>
        ))}
      </ul>
    </div>
  )
}
