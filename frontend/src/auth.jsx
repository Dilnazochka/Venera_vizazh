import { createContext, useContext, useEffect, useState } from 'react'
import { loadSession, saveSession } from './api'

const AuthContext = createContext(null)
export const useAuth = () => useContext(AuthContext)

export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession)
  const update = (s) => { saveSession(s); setSession(s) }
  useEffect(() => {
    const expired = () => update(null)
    window.addEventListener('session-expired', expired)
    return () => window.removeEventListener('session-expired', expired)
  }, [])
  return <AuthContext value={{ user: session?.user ?? null, signIn: update, signOut: () => update(null) }}>{children}</AuthContext>
}

export const homeOf = (user) => ({ CLIENT: '/my', MASTER: '/schedule', ADMIN: '/admin' })[user?.role] ?? '/'
