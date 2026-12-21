import { Link } from 'react-router-dom'
import { Zap, Brain, Trophy, MessagesSquare } from 'lucide-react'

export default function Landing() {
  const f = [[Zap, 'Real-time scores', 'Every ball over WebSockets with automatic replay after reconnects.'],
    [Brain, 'AI commentary & Q&A', 'Commentary and answers grounded in stored match data.'],
    [Trophy, 'Predict & win', 'Predict each over and climb the live leaderboard.'],
    [MessagesSquare, 'Fan chat', 'Moderated live chat with fans around the world.']]
  return (
    <div className="space-y-10">
      <section className="py-10 text-center">
        <h1 className="text-5xl font-black tracking-tight md:text-6xl">The pulse of every <span className="text-pitch">ball</span>.</h1>
        <p className="mx-auto mt-4 max-w-xl text-white/70">KrikBuzz Live is a real-time cricket match centre. A demo match is always live, day and night.</p>
        <div className="mt-6 flex justify-center gap-3"><Link className="btn" to="/live">Watch live</Link><Link className="btn-ghost" to="/signup">Create account</Link></div>
      </section>
      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {f.map(([Icon, t, d]) => <div key={t} className="card"><Icon className="text-pitch" /><h3 className="mt-2 font-bold">{t}</h3><p className="text-sm text-white/60">{d}</p></div>)}
      </section>
    </div>
  )
}
