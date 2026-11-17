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
      setError(errorMessage(e) === 'Invalid or expired token' ? 'Link inválido ou expirado. Peça um novo.' : errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthLayout title="Nova senha">
      {done ? (
        <div className="flex flex-col gap-3">
          <Alert type="success">Senha atualizada. Você já pode entrar com a nova senha.</Alert>
          <Link to="/login" className="text-sm text-forest hover:text-terra">
            Ir para o login →
          </Link>
        </div>
      ) : (
        <form onSubmit={onSubmit} className="flex flex-col gap-4">
          {error && <Alert type="error">{error}</Alert>}
          <Field label="Código do link" value={token} onChange={(e) => setToken(e.target.value)} required />
          <Field
            label="Nova senha"
            type="password"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            hint="Mínimo de 8 caracteres"
            required
            autoFocus
          />
          <Button type="submit" disabled={busy}>
            {busy ? 'Salvando…' : 'Atualizar senha'}
          </Button>
        </form>
      )}
    </AuthLayout>
  )
}
