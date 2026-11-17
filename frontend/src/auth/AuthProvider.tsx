import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { api, tokenStore } from '../api/client'
import { AuthContext, type Role } from './auth-context'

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
  const [profile, setProfile] = useState<{ token: string; role: Role; name: string } | null>(null)

  useEffect(() => {
    const onLogout = () => setToken(null)
    window.addEventListener('auth:logout', onLogout)
    return () => window.removeEventListener('auth:logout', onLogout)
  }, [])

  useEffect(() => {
    if (!token) return

    let cancelled = false
    api<{ role: Role; name: string }>('/api/me')
      .then((me) => !cancelled && setProfile({ token, role: me.role, name: me.name }))
      .catch(() => undefined)

    return () => {
      cancelled = true
    }
  }, [token])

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

  const value = useMemo(() => {
    const current = profile?.token === token ? profile : null
    const role = current?.role ?? null
    return {
      token,
      email: emailFromToken(token),
      name: current?.name ?? null,
      role,
      isAdmin: role === 'ADMIN',
      login,
      register,
      logout,
    }
  }, [token, profile, login, register, logout])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
