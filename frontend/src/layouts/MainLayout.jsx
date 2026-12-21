import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { useOnline } from '../hooks/useOnline'

export default function MainLayout() {
  const { user, logout } = useAuth()
  const nav = useNavigate()
  const online = useOnline()
  const link = ({ isActive }) => `rounded px-2 py-1 text-sm ${isActive ? 'text-pitch' : 'text-white/80 hover:text-white'}`
  return (
    <div className="min-h-screen">
      <a href="#main-content" className="sr-only focus:not-sr-only focus:fixed focus:z-50 focus:bg-navy-900 focus:p-3 focus:text-pitch">Skip to content</a>
      {!online && <div className="bg-red-600 py-1 text-center text-sm font-semibold" role="alert">You are offline. Scores shown may be out of date.</div>}
      <header className="sticky top-0 z-40 border-b border-white/10 bg-navy-900/95 backdrop-blur">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-3 px-4 py-3">
          <Link to="/" className="text-xl font-black tracking-tight">KRIK<span className="text-pitch">BUZZ</span> LIVE</Link>
          <nav className="flex flex-wrap gap-1" aria-label="Main navigation">
            <NavLink to="/live" className={link}>Live</NavLink>
            <NavLink to="/players" className={link}>Players</NavLink>
            <NavLink to="/history" className={link}>History</NavLink>
            {user?.role === 'ADMIN' && <NavLink to="/admin" className={link}>Admin</NavLink>}
          </nav>
          <div className="ml-auto flex items-center gap-2">
            {user ? (<>
              <NavLink to="/profile" className={link}>{user.name}</NavLink>
              <button className="btn-ghost" onClick={async () => { await logout(); nav('/') }}>Logout</button>
            </>) : (<>
              <Link to="/login" className="btn-ghost">Log in</Link><Link to="/signup" className="btn">Sign up</Link>
            </>)}
          </div>
        </div>
      </header>
      <main id="main-content" tabIndex={-1} className="mx-auto max-w-6xl px-4 py-6"><Outlet /></main>
    </div>
  )
}
