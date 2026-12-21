import { useEffect, useState } from 'react'
import api from '../services/api'

export default function Leaderboard({ tick }) {
  const [rows, setRows] = useState(null)
  useEffect(() => { api.get('/api/matches/demo/leaderboard').then((r) => setRows(r.data.leaderboard)).catch(() => setRows([])) }, [tick])
  if (!rows) return <div className="skeleton h-24" />
  if (!rows.length) return <p className="text-white/50">No scored predictions yet. Be the first!</p>
  return (
    <table className="w-full text-sm"><thead className="text-left text-white/50"><tr><th>#</th><th>Fan</th><th>Pts</th><th>Hit</th><th>Acc</th></tr></thead>
      <tbody>{rows.map((r) => (
        <tr key={r.userId} className="border-t border-white/10"><td className="py-1">{r.rank}</td><td>{r.name}</td><td className="font-bold">{r.points}</td><td>{r.correct}/{r.scored}</td><td>{r.accuracy}%</td></tr>
      ))}</tbody></table>
  )
}
