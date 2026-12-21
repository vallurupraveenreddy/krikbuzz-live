import { createContext, useContext, useState, useCallback } from 'react'
import api from '../services/api'

const Ctx = createContext(null)
export const useAuth = () => useContext(Ctx)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => { try { return JSON.parse(localStorage.getItem('kb_user')) } catch { return null } })

  const save = (data) => {
    localStorage.setItem('kb_token', data.token)
    localStorage.setItem('kb_user', JSON.stringify(data.user))
    setUser(data.user)
  }
  const login = useCallback(async (email, password) => save((await api.post('/api/auth/login', { email, password })).data), [])
  const signup = useCallback(async (name, email, password) => save((await api.post('/api/auth/signup', { name, email, password })).data), [])
  const logout = useCallback(async () => {
    try { await api.post('/api/auth/logout') } catch { /* token may already be invalid */ }
    localStorage.removeItem('kb_token'); localStorage.removeItem('kb_user'); setUser(null)
  }, [])
  return <Ctx.Provider value={{ user, login, signup, logout }}>{children}</Ctx.Provider>
}
