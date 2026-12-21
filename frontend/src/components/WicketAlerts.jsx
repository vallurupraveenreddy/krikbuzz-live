
import { useState } from 'react'
import { Bell } from 'lucide-react'
import api, { errMsg } from '../services/api'
import { useToast } from '../context/ToastContext'

export default function WicketAlerts() {
  const toast = useToast()
  const [busy, setBusy] = useState(false)

  async function enable() {
    setBusy(true)
    try {
      if (!('serviceWorker' in navigator) || !('PushManager' in window))
        throw new Error('Push notifications are not supported')
      if (await Notification.requestPermission() !== 'granted')
        throw new Error('Notification permission was not granted')
      const { data } = await api.get('/api/push/key')
      if (!data.enabled) throw new Error('Push is not configured')
      await navigator.serviceWorker.register('/sw.js')
      const reg = await navigator.serviceWorker.ready
      const raw = atob(data.publicKey.replace(/-/g, '+').replace(/_/g, '/'))
      const key = Uint8Array.from(raw, c => c.charCodeAt(0))
      const subscription = await reg.pushManager.getSubscription()
        || await reg.pushManager.subscribe({
          userVisibleOnly: true, applicationServerKey: key
        })
      await api.post('/api/push/subscribe', subscription.toJSON())
      toast('Wicket notifications enabled')
    } catch (e) { toast(errMsg(e), 'error') }
    finally { setBusy(false) }
  }

  async function disable() {
    setBusy(true)
    try {
      const reg = await navigator.serviceWorker.getRegistration()
      const sub = await reg?.pushManager.getSubscription()
      if (sub) {
        await api.delete('/api/push/subscribe', { data: {endpoint: sub.endpoint} })
        await sub.unsubscribe()
      }
      toast('Wicket notifications disabled')
    } catch (e) { toast(errMsg(e), 'error') }
    finally { setBusy(false) }
  }

  return <div className="flex flex-wrap gap-2">
    <button className="btn-ghost inline-flex items-center gap-2"
       disabled={busy} onClick={enable}><Bell size={16}/> Enable wicket alerts</button>
    <button className="btn-ghost" disabled={busy} onClick={disable}>Disable alerts</button>
  </div>
}
