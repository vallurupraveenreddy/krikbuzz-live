import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { errMsg } from '../services/api'

function Form({ mode }) {
  const { login, signup } = useAuth()
  const nav = useNavigate()
  const [f, setF] = useState({ name: '', email: '', password: '' })
  const [err, setErr] = useState('')
  const [busy, setBusy] = useState(false)
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  const submit = async (e) => {
    e.preventDefault(); setErr(''); setBusy(true)
    try { mode === 'login' ? await login(f.email, f.password) : await signup(f.name, f.email, f.password); nav('/live') }
    catch (x) { setErr(errMsg(x)) }
    setBusy(false)
  }
  return (
    <form onSubmit={submit} className="card mx-auto max-w-sm space-y-3">
      <h1 className="text-2xl font-bold">{mode === 'login' ? 'Log in' : 'Create your account'}</h1>
      {mode === 'signup' && <label className="block text-sm">Name<input className="input mt-1" required value={f.name} onChange={set('name')} /></label>}
      <label className="block text-sm">Email<input className="input mt-1" type="email" required value={f.email} onChange={set('email')} /></label>
      <label className="block text-sm">Password<input className="input mt-1" type="password" required minLength={mode === 'signup' ? 8 : 1} value={f.password} onChange={set('password')} /></label>
      {err && <p className="text-sm text-red-300" role="alert">{err}</p>}
      <button className="btn w-full" disabled={busy}>{busy ? 'Please wait...' : mode === 'login' ? 'Log in' : 'Sign up'}</button>
      <p className="text-sm text-white/60">{mode === 'login' ? <>New here? <Link className="text-pitch" to="/signup">Sign up</Link></> : <>Have an account? <Link className="text-pitch" to="/login">Log in</Link></>}</p>
    </form>
  )
}
export const Login = () => <Form mode="login" />
export const Signup = () => <Form mode="signup" />
