import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { api, tokenStore } from '../api/client'
import { AuthContext } from './auth-context'

function emailFromToken(token: string | null): string | null {
  if (!token) return null
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return (JSON.parse(atob(payload)) as { sub?: string }).sub ?? null
  } catch {
    return null
  }
}

export default function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(() => tokenStore.get())

  useEffect(() => {
    const onLogout = () => setToken(null)
    window.addEventListener('auth:logout', onLogout)
    return () => window.removeEventListener('auth:logout', onLogout)
  }, [])

  const login = useCallback(async (email: string, password: string) => {
    const { token: newToken } = await api<{ token: string }>('/api/auth/login', {
      body: { email, password },
    })
    tokenStore.set(newToken)
    setToken(newToken)
  }, [])

  const register = useCallback(
    async (name: string, email: string, password: string) => {
      await api('/api/auth/register', { body: { name, email, password } })
      await login(email, password)
    },
    [login],
  )

  const logout = useCallback(() => {
    tokenStore.clear()
    setToken(null)
  }, [])

  const value = useMemo(
    () => ({ token, email: emailFromToken(token), login, register, logout }),
    [token, login, register, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
