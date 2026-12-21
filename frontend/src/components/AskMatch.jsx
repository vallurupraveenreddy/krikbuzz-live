import WicketAlerts from './WicketAlerts'
import { useState, useRef } from 'react'
import { Mic, Send, Volume2 } from 'lucide-react'
import api, { errMsg } from '../services/api'
import { useToast } from '../context/ToastContext'

const SR = typeof window !== 'undefined' ? window.SpeechRecognition || window.webkitSpeechRecognition : null

export default function AskMatch() {
  const toast = useToast()
  const [q, setQ] = useState('')
  const [answer, setAnswer] = useState('')
  const [busy, setBusy] = useState(false)
  const [listening, setListening] = useState(false)
  const rec = useRef(null)

  const ask = async (question) => {
    if (!question.trim()) return
    setBusy(true); setAnswer('')
    try { setAnswer((await api.post('/api/matches/demo/ask', { question })).data.answer) }
    catch (e) { toast(errMsg(e), 'error') }
    setBusy(false)
  }
  const speak = (t) => { if ('speechSynthesis' in window && t) window.speechSynthesis.speak(new SpeechSynthesisUtterance(t)) }
  const listen = () => {
    if (!SR) return toast('Voice input is not supported in this browser. Please type your question.', 'error')
    const r = new SR(); rec.current = r; r.lang = 'en-US'
    r.onstart = () => setListening(true)
    r.onend = () => setListening(false)
    r.onerror = () => { setListening(false); toast('Could not hear you. Try typing.', 'error') }
    r.onresult = (e) => { const t = e.results[0][0].transcript; setQ(t); ask(t) }
    r.start()
  }
  return (
    <div className="space-y-3">
      <WicketAlerts />
      <form onSubmit={(e) => { e.preventDefault(); ask(q) }} className="flex gap-2">
        <input className="input" value={q} onChange={(e) => setQ(e.target.value)} maxLength={300} placeholder="Who is the top scorer?" aria-label="Question about the match" />
        <button type="button" onClick={listen} className={`btn-ghost ${listening ? 'bg-red-500/30' : ''}`} aria-label="Ask by voice"><Mic size={18} /></button>
        <button className="btn" disabled={busy} aria-label="Ask"><Send size={18} /></button>
      </form>
      {busy && <div className="skeleton h-12" />}
      {answer && (
        <div className="rounded-lg bg-white/5 p-3 text-sm"><p>{answer}</p>
          <button className="btn-ghost mt-2 inline-flex items-center gap-1" onClick={() => speak(answer)}><Volume2 size={14} /> Read aloud</button></div>
      )}
      <p className="text-xs text-white/40">Answers come from stored match data only. {SR ? '' : 'Voice input needs Chrome or Edge.'}</p>
    </div>
  )
}
