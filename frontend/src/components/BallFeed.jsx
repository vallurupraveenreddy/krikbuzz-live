import { ballLabel } from '../utils/balls'

export default function BallFeed({ balls }) {
  const list = [...balls].reverse().slice(0, 40)
  return (
    <section className="card" aria-label="Ball by ball commentary">
      <h2 className="mb-3 text-lg font-bold">Ball-by-ball</h2>
      {list.length === 0 && <p className="text-white/50">Waiting for the next delivery...</p>}
      <ul className="space-y-2">
        {list.map((b) => (
          <li key={b.seq} className="flex gap-3 rounded-lg bg-white/5 p-2 text-sm">
            <span className="w-12 shrink-0 text-white/50">{b.over}.{b.ball}</span>
            <span className={`grid h-7 w-7 shrink-0 place-items-center rounded-full text-xs font-bold ${b.wicket ? 'bg-red-500' : b.runs >= 4 ? 'bg-pitch text-navy-950' : 'bg-white/10'}`}>{ballLabel(b)}</span>
            <span>{b.commentary}</span>
          </li>
        ))}
      </ul>
    </section>
  )
}
