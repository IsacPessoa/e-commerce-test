import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import AuthLayout from '../components/AuthLayout'
import { Alert, Button, Field } from '../components/ui'

export default function ResetPasswordPage() {
  const [params] = useSearchParams()
  const [token, setToken] = useState(params.get('token') ?? '')
  const [newPassword, setNewPassword] = useState('')
  const [done, setDone] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await api('/api/auth/reset-password', { body: { token, newPassword } })
      setDone(true)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthLayout title="Choose a new password">
      {done ? (
        <div className="space-y-3">
          <Alert type="success">Password updated. You can log in with the new password now.</Alert>
          <Link to="/login" className="text-sm text-indigo-600 hover:underline">
            Go to login
          </Link>
        </div>
      ) : (
        <form onSubmit={onSubmit} className="space-y-4">
          {error && <Alert type="error">{error}</Alert>}
          <Field label="Reset token" value={token} onChange={(e) => setToken(e.target.value)} required />
          <Field
            label="New password"
            type="password"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            hint="At least 8 characters"
            required
            autoFocus
          />
          <Button type="submit" disabled={busy} className="w-full">
            {busy ? 'Saving...' : 'Update password'}
          </Button>
        </form>
      )}
    </AuthLayout>
  )
}
