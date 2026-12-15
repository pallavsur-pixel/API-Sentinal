import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useNavigate } from 'react-router-dom'
import { authApi } from '../services/auth'
import { session } from '../services/api'
import type { User } from '../types/api'

interface AuthContextValue {
  user: User | null
  isAuthenticated: boolean
  login: (email: string, password: string) => Promise<void>
  register: (name: string, email: string, password: string) => Promise<void>
  logout: () => void
}
const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(() => session.getUser())
  const navigate = useNavigate()

  const logout = () => {
    session.clear()
    setUser(null)
  }
  useEffect(() => {
    const expired = () => { logout(); navigate('/login', { replace: true }) }
    window.addEventListener('sentinel:unauthorized', expired)
    return () => window.removeEventListener('sentinel:unauthorized', expired)
  }, [navigate])

  const value = useMemo<AuthContextValue>(() => ({
    user,
    isAuthenticated: Boolean(user && session.getToken()),
    async login(email, password) {
      const response = await authApi.login({ email, password })
      session.set(response.accessToken, response.user)
      setUser(response.user)
    },
    async register(name, email, password) {
      await authApi.register({ name, email, password })
    },
    logout,
  }), [user])
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used within AuthProvider')
  return context
}
