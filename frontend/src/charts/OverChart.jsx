import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer } from 'recharts'

export default function OverChart({ stats }) {
  const data = stats?.runsPerOver || []
  return (
    <section className="card" aria-label="Runs per over chart">
      <h2 className="mb-2 text-lg font-bold">Runs per over</h2>
      {data.length === 0 ? <p className="text-white/50">No overs yet.</p> : (
        <div className="h-48"><ResponsiveContainer>
          <BarChart data={data}><XAxis dataKey="over" stroke="#94a3b8" /><YAxis stroke="#94a3b8" allowDecimals={false} />
            <Tooltip contentStyle={{ background: '#111b2e', border: 'none' }} /><Bar dataKey="runs" fill="#22c55e" radius={[4, 4, 0, 0]} /></BarChart>
        </ResponsiveContainer></div>
      )}
    </section>
  )
}
