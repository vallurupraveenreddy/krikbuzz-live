import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { Send } from 'lucide-react'
import api, { errMsg } from '../services/api'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'

export default function Chat({ messages }) {
  const { user } = useAuth()
  const toast = useToast()
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const end = useRef(null)
  useEffect(() => { end.current?.scrollIntoView({ behavior: 'smooth' }) }, [messages.length])

  const send = async (e) => {
    e.preventDefault()
    if (!text.trim()) return
    setBusy(true)
    try { await api.post('/api/matches/demo/chat', { message: text }); setText('') }
    catch (err) { toast(err?.response?.status === 422 ? 'Message blocked by moderation' : errMsg(err), 'error') }
    setBusy(false)
  }
  return (
    <div className="flex h-96 flex-col">
      <ul className="flex-1 space-y-2 overflow-y-auto pr-1" aria-live="polite">
        {messages.length === 0 && <li className="text-white/50">No messages yet. Say hello!</li>}
        {messages.map((m) => (
          <li key={m.id} className="rounded-lg bg-white/5 p-2 text-sm">
            <span className="font-semibold text-pitch">{m.user}</span> <span className="text-xs text-white/40">{new Date(m.createdAt).toLocaleTimeString()}</span>
            {/* rendered as plain text, never as HTML */}
            <div>{m.message}</div>
          </li>
        ))}
        <div ref={end} />
      </ul>
      {user ? (
        <form onSubmit={send} className="mt-2 flex gap-2">
          <input className="input" value={text} onChange={(e) => setText(e.target.value)} maxLength={300} placeholder="Cheer your team..." aria-label="Chat message" />
          <button className="btn" disabled={busy} aria-label="Send message"><Send size={18} /></button>
        </form>
      ) : <p className="mt-2 text-sm text-white/70"><Link className="text-pitch underline" to="/login">Log in</Link> to chat.</p>}
    </div>
  )
}
