import { useEffect, useRef, useState, useCallback } from 'react'
import api, { WS_URL } from '../services/api'
import { mergeBalls, hasGap, backoff } from '../utils/balls'

/**
 * Native WebSocket with: auto-connect, last-seq tracking, exponential-backoff reconnect,
 * replay via ?since=lastSeq, duplicate-safe merging and gap detection (REST resync).
 * status: connecting | live | reconnecting | offline
 */
export function useMatchSocket(matchId = 'demo') {
  const [status, setStatus] = useState('connecting')
  const [balls, setBalls] = useState([])
  const [chat, setChat] = useState([])
  const [ticks, setTicks] = useState({ leaderboard: 0, summary: 0 })
  const lastSeq = useRef(0)
  const attempt = useRef(0)
  const ws = useRef(null)
  const timer = useRef(null)
  const closed = useRef(false)

  const addBalls = useCallback((incoming) => {
    if (!incoming.length) return
    lastSeq.current = Math.max(lastSeq.current, ...incoming.map((b) => b.seq))
    setBalls((cur) => mergeBalls(cur, incoming))
  }, [])

  const syncing = useRef(false)
  const recoveryTarget = useRef(0)

  const resync = useCallback(async (targetSeq) => {
    recoveryTarget.current = Math.max(recoveryTarget.current, targetSeq)
    if (syncing.current) return
    syncing.current = true

    try {
      while (!closed.current && lastSeq.current < recoveryTarget.current) {
        const before = lastSeq.current
        const { data } = await api.get(`/api/matches/${matchId}/balls`, {
          params: { since: before, limit: 500 }
        })

        if (closed.current || !data.balls.length) break
        addBalls(data.balls)
        if (lastSeq.current <= before) break
      }
    } catch { /* next incoming ball or reconnect retries recovery */ }
    finally { syncing.current = false }
  }, [matchId, addBalls])

  const connect = useCallback(() => {
    if (closed.current) return
    setStatus(attempt.current === 0 ? 'connecting' : 'reconnecting')
    const sock = new WebSocket(`${WS_URL}/ws?matchId=${matchId}&since=${lastSeq.current}`)
    ws.current = sock
    sock.onopen = () => { attempt.current = 0; setStatus('live') }
    sock.onmessage = (m) => {
      let ev; try { ev = JSON.parse(m.data) } catch { return }
      if (ev.type === 'ball') {
        if (hasGap(lastSeq.current, ev.seq)) resync(ev.seq)
        else addBalls([ev])
      } else if (ev.type === 'commentary') {
        setBalls((cur) => cur.map((b) => (b.seq === ev.seq ? { ...b, commentary: ev.commentary } : b)))
      } else if (ev.type === 'chat') {
        setChat((c) => (c.some((x) => x.id === ev.id) ? c : [...c, ev].slice(-100)))
      } else if (ev.type === 'leaderboard') setTicks((t) => ({ ...t, leaderboard: t.leaderboard + 1 }))
      else if (ev.type === 'summary') setTicks((t) => ({ ...t, summary: t.summary + 1 }))
    }
    sock.onclose = () => {
      if (closed.current) return
      setStatus(navigator.onLine ? 'reconnecting' : 'offline')
      timer.current = setTimeout(connect, backoff(attempt.current++))
    }
    sock.onerror = () => sock.close()
  }, [matchId, addBalls, resync])

  useEffect(() => {
    closed.current = false
    ;(async () => {
      try {   // start from the recent past, not from the beginning of an endless match
        const { data } = await api.get(`/api/matches/${matchId}/state`)
        const from = Math.max(0, data.lastSeq - 40)
        const res = await api.get(`/api/matches/${matchId}/balls`, { params: { since: from, limit: 500 } })
        lastSeq.current = from
        addBalls(res.data.balls)
        const h = await api.get(`/api/matches/${matchId}/chat`)
        setChat(h.data.messages.map((m) => ({ ...m, user: m.user })))
      } catch { /* socket will still connect and replay from 0-ish */ }
      connect()
    })()
    const online = () => { if (ws.current?.readyState === WebSocket.OPEN) return; clearTimeout(timer.current); attempt.current = 0; connect() }
    window.addEventListener('online', online)
    return () => { closed.current = true; clearTimeout(timer.current); window.removeEventListener('online', online); ws.current?.close() }
  }, [matchId, connect, addBalls])

  return { status, balls, chat, ticks, lastSeq: balls.length ? balls[balls.length - 1].seq : 0 }
}
