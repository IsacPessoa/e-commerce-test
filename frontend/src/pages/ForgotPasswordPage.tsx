import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import AuthLayout from '../components/AuthLayout'
import { Alert, Button, Field } from '../components/ui'

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [sent, setSent] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await api('/api/auth/forgot-password', { body: { email } })
      setSent(true)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthLayout title="Esqueci minha senha">
      {sent ? (
        <div className="flex flex-col gap-3">
          <Alert type="success">Se o e-mail existir, enviamos um link para redefinir a senha.</Alert>
          {import.meta.env.DEV && (
            <p className="text-sm text-muted">
              Ambiente de teste: não há servidor de e-mail real. Abra o{' '}
              <a href="http://localhost:8025" target="_blank" rel="noreferrer" className="text-forest underline">
                Mailpit
              </a>{' '}
              para ler a mensagem e seguir o link.
            </p>
          )}
        </div>
      ) : (
        <form onSubmit={onSubmit} className="flex flex-col gap-4">
          <p className="text-sm text-muted">Informe o e-mail da sua conta e enviaremos um link para criar uma nova senha.</p>
          {error && <Alert type="error">{error}</Alert>}
          <Field label="E-mail" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoFocus />
          <Button type="submit" disabled={busy}>
            {busy ? 'Enviando…' : 'Enviar link'}
          </Button>
        </form>
      )}
      <Link to="/login" className="text-sm text-forest hover:text-terra">
        ← Voltar para o login
      </Link>
    </AuthLayout>
  )
}
