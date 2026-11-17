import type { ReactNode } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { Card } from './ui'

export default function AuthLayout({ title, children }: { title: string; children: ReactNode }) {
  const { token } = useAuth()
  if (token) return <Navigate to="/" replace />

  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4">
      <div className="w-full max-w-sm">
        <p className="mb-6 text-center text-2xl font-bold text-indigo-600">Shop Test</p>
        <Card>
          <h1 className="mb-4 text-lg font-semibold text-slate-900">{title}</h1>
          {children}
        </Card>
      </div>
    </div>
  )
}
