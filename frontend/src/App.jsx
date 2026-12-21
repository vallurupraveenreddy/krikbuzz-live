import { BrowserRouter, Routes, Route } from 'react-router-dom'
import { AuthProvider } from './context/AuthContext'
import { ToastProvider } from './context/ToastContext'
import MainLayout from './layouts/MainLayout'
import Landing from './pages/Landing'
import { Login, Signup } from './pages/AuthPages'
import Dashboard from './pages/Dashboard'
import { Players, History, Profile, Admin } from './pages/Misc'

export default function App() {
  return (
    <AuthProvider><ToastProvider><BrowserRouter>
      <Routes><Route element={<MainLayout />}>
        <Route path="/" element={<Landing />} /><Route path="/live" element={<Dashboard />} />
        <Route path="/login" element={<Login />} /><Route path="/signup" element={<Signup />} />
        <Route path="/players" element={<Players />} /><Route path="/history" element={<History />} />
        <Route path="/profile" element={<Profile />} /><Route path="/admin" element={<Admin />} />
        <Route path="*" element={<p className="py-20 text-center text-white/60">Page not found.</p>} />
      </Route></Routes>
    </BrowserRouter></ToastProvider></AuthProvider>
  )
}
