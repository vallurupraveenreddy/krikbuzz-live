import WicketAlerts from '../components/WicketAlerts'
import { useEffect, useState, useRef } from 'react'
import api from '../services/api'
import { useMatchSocket } from '../websocket/useMatchSocket'
import { useOnline } from '../hooks/useOnline'
import Scoreboard, { StatusPill } from '../components/Scoreboard'
import BallFeed from '../components/BallFeed'
import OverChart from '../charts/OverChart'
import Predictions from '../components/Predictions'
import Leaderboard from '../components/Leaderboard'
import Chat from '../components/Chat'
import AskMatch from '../components/AskMatch'
import Summaries from '../components/Summaries'

const TABS = ['Predict', 'Leaderboard', 'Chat', 'Ask AI']

export default function Dashboard() {
  const { status, balls, chat, ticks, lastSeq } = useMatchSocket('demo')
  const online = useOnline()
  const [state, setState] = useState(() => { try { return JSON.parse(localStorage.getItem('kb_last_state')) } catch { return null } })
  const [stats, setStats] = useState(null)
  const [tab, setTab] = useState('Predict')
  const [stale, setStale] = useState(true)
  const t = useRef(null)

  // Scoreboard is always re-read from the database-backed API after each ball (debounced).
  useEffect(() => {
    clearTimeout(t.current)
    t.current = setTimeout(async () => {
      try {
        const s = (await api.get('/api/matches/demo/state')).data
        setState(s); setStale(false); localStorage.setItem('kb_last_state', JSON.stringify(s))
        const last = balls[balls.length - 1]
        if (!stats || !last || last.ball === 6 || last.wicket) setStats((await api.get('/api/matches/demo/stats')).data)
      } catch { setStale(true) }
    }, 150)
    return () => clearTimeout(t.current)
  }, [lastSeq, online]) // eslint-disable-line react-hooks/exhaustive-deps

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold">Live Match Centre</h1>
        <div role="status" aria-live="polite"><StatusPill status={online ? status : 'offline'} /></div>
      </div>
      <div className="grid gap-4 lg:grid-cols-3 lg:items-start">
        <div className="min-w-0 lg:col-span-2 lg:col-start-1 lg:row-start-1">
          <Scoreboard s={state} stale={stale || !online} />
          <WicketAlerts />
        </div>
        <aside className="card h-fit min-w-0 lg:col-start-3 lg:row-start-1 lg:row-span-2" aria-label="Fan zone">
          <div className="mb-3 grid grid-cols-2 gap-1 sm:grid-cols-4"
          role="tablist" aria-label="Fan features"
          onKeyDown={(e) => {
            const i = TABS.indexOf(tab)
            let next
            if (e.key === 'ArrowRight') next = (i + 1) % TABS.length
            else if (e.key === 'ArrowLeft') next = (i + TABS.length - 1) % TABS.length
            else if (e.key === 'Home') next = 0
            else if (e.key === 'End') next = TABS.length - 1
            else return
            e.preventDefault()
            setTab(TABS[next])
            e.currentTarget.querySelectorAll('[role="tab"]')[next].focus()
          }}>
            {TABS.map((x, i) => (
              <button key={x} id={`fan-tab-${i}`} role="tab" aria-controls={`fan-panel-${i}`} tabIndex={tab === x ? 0 : -1} aria-selected={tab === x} onClick={() => setTab(x)}
                className={`flex-1 rounded-lg px-2 py-2 text-xs font-semibold sm:text-sm ${tab === x ? 'bg-pitch text-navy-950' : 'bg-white/5 hover:bg-white/10'}`}>{x}</button>
            ))}
          </div>
          {TABS.map((x, i) => (
            <div key={x} id={`fan-panel-${i}`} role="tabpanel"
              aria-labelledby={`fan-tab-${i}`} hidden={tab !== x}>
              {tab === x && x === 'Predict' && <Predictions state={state} tick={ticks.leaderboard} stale={stale || !online} />}
              {tab === x && x === 'Leaderboard' && <Leaderboard tick={ticks.leaderboard} />}
              {tab === x && x === 'Chat' && <Chat messages={chat} />}
              {tab === x && x === 'Ask AI' && <AskMatch />}
            </div>
          ))}
        </aside>

        <div className="min-w-0 space-y-4 lg:col-span-2 lg:col-start-1 lg:row-start-2">
          <BallFeed balls={balls} />
          <OverChart stats={stats} />
          <Summaries tick={ticks.summary} />
        </div>
      </div>
    </div>
  )
}
