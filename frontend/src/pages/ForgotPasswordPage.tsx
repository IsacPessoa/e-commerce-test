import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import AuthLayout from '../components/AuthLayout'
import { Alert, Button, Field } from '../components/ui'

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [message, setMessage] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const response = await api<{ message: string }>('/api/auth/forgot-password', { body: { email } })
      setMessage(response.message)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthLayout title="Forgot password">
      {message ? (
        <div className="space-y-3">
          <Alert type="success">{message}</Alert>
          <p className="text-sm text-slate-600">
            There is no real mail server here: open{' '}
            <a href="http://localhost:8025" target="_blank" rel="noreferrer" className="text-indigo-600 hover:underline">
              Mailpit
            </a>{' '}
            to read the email and follow the link.
          </p>
        </div>
      ) : (
        <form onSubmit={onSubmit} className="space-y-4">
          {error && <Alert type="error">{error}</Alert>}
          <Field label="Email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoFocus />
          <Button type="submit" disabled={busy} className="w-full">
            {busy ? 'Sending...' : 'Send reset link'}
          </Button>
        </form>
      )}
      <p className="mt-4 text-sm">
        <Link to="/login" className="text-indigo-600 hover:underline">
          Back to login
        </Link>
      </p>
    </AuthLayout>
  )
}
