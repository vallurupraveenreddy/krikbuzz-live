import axios from 'axios'

export const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080'
export const WS_URL = import.meta.env.VITE_WS_URL || API_URL.replace(/^http/, 'ws')

const api = axios.create({ baseURL: API_URL, timeout: 15000 })
api.interceptors.request.use((cfg) => {
  const t = localStorage.getItem('kb_token')
  if (t) cfg.headers.Authorization = `Bearer ${t}`
  return cfg
})

/** Turn any axios error into a readable message. */
export const errMsg = (e) => e?.response?.data?.error || (e?.response ? `Request failed (${e.response.status})` : 'Network error')
export default api
