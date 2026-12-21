import { createContext, useContext, useState, useCallback } from 'react'

const Ctx = createContext(() => {})
export const useToast = () => useContext(Ctx)

export function ToastProvider({ children }) {
  const [items, setItems] = useState([])
  const toast = useCallback((text, kind = 'info') => {
    const id = Math.random()
    setItems((x) => [...x, { id, text, kind }])
    setTimeout(() => setItems((x) => x.filter((i) => i.id !== id)), 3500)
  }, [])
  return (
    <Ctx.Provider value={toast}>
      {children}
      <div className="fixed bottom-4 right-4 z-50 space-y-2" role="status" aria-live="polite">
        {items.map((i) => (
          <div key={i.id} className={`rounded-lg px-4 py-2 text-sm shadow-lg ${i.kind === 'error' ? 'bg-red-600' : i.kind === 'success' ? 'bg-green-600' : 'bg-navy-700'}`}>{i.text}</div>
        ))}
      </div>
    </Ctx.Provider>
  )
}
