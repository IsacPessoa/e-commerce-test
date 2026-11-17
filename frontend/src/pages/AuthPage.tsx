import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom'
import { errorMessage } from '../api/client'
import { useAuth } from '../auth/useAuth'
import RemoteImage from '../components/RemoteImage'
import { Alert, Button, Container, Field } from '../components/ui'

const SIDE_IMAGE =
  'https://images.unsplash.com/photo-1490481651871-ab68de25d43d?w=900&h=1200&fit=crop&crop=center&q=80'

type Tab = 'login' | 'signup'

function safeNext(value: string | null) {
  return value && value.startsWith('/') && !value.startsWith('//') ? value : '/'
}

export default function AuthPage({ initialTab }: { initialTab: Tab }) {
  const { token, login, register } = useAuth()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const next = safeNext(params.get('next'))

  const [tab, setTab] = useState<Tab>(initialTab)
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (token && !busy) return <Navigate to={next} replace />

  const signup = tab === 'signup'

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)

    if (signup && !name.trim()) return setError('Informe seu nome.')
    if (!/\S+@\S+\.\S+/.test(email)) return setError('Informe um e-mail válido.')
    if (password.length < 8) return setError('A senha deve ter pelo menos 8 caracteres.')
    if (signup && password !== confirm) return setError('As senhas não coincidem.')

    setBusy(true)
    try {
      if (signup) await register(name.trim(), email, password)
      else await login(email, password)
      navigate(next, { replace: true })
    } catch (e) {
      setError(errorMessage(e) === 'Invalid email or password' ? 'E-mail ou senha incorretos.' : errorMessage(e))
      setBusy(false)
    }
  }

  const tabClass = (active: boolean) =>
    `-mb-px cursor-pointer border-b-2 pb-3 text-[15px] transition-colors ${
      active ? 'border-terra font-semibold text-ink' : 'border-transparent text-faint'
    }`

  return (
    <Container width={1120} className="pt-10">
      <div className="grid overflow-hidden rounded-[20px] border border-line bg-paper md:grid-cols-2">
        <div className="relative hidden min-h-[560px] bg-sand-3 md:block">
          <RemoteImage
            src={SIDE_IMAGE}
            alt="Ateliê"
            className="absolute inset-0"
            fallback={<div className="absolute inset-0 bg-sand-3" />}
          />
          <div className="absolute inset-x-0 bottom-0 flex flex-col gap-3 bg-gradient-to-t from-[#1a2420]/85 to-transparent p-8 text-cream">
            <div className="font-serif text-[40px] leading-none">Sua conta Ateliê</div>
            <div className="flex flex-col gap-1.5 text-sm">
              <span>✓ Acompanhe seus pedidos</span>
              <span>✓ Salve endereços e compre mais rápido</span>
              <span>✓ Receba o status de cada entrega por e-mail</span>
            </div>
          </div>
        </div>

        <div className="flex flex-col justify-center gap-[22px] p-[clamp(28px,5vw,56px)]">
          <div className="flex gap-7 border-b border-line" role="tablist">
            <button role="tab" aria-selected={!signup} onClick={() => { setTab('login'); setError(null) }} className={tabClass(!signup)}>
              Entrar
            </button>
            <button role="tab" aria-selected={signup} onClick={() => { setTab('signup'); setError(null) }} className={tabClass(signup)}>
              Criar conta
            </button>
          </div>

          <div>
            <h1 className="font-serif text-[44px] leading-none font-normal">
              {signup ? 'Criar conta' : 'Bem-vindo de volta'}
            </h1>
            <p className="mt-2 text-sm text-muted">
              {signup ? 'Leva menos de um minuto.' : 'Entre para acompanhar pedidos e finalizar compras mais rápido.'}
            </p>
          </div>

          <form onSubmit={onSubmit} className="flex flex-col gap-3" noValidate>
            {signup && (
              <Field label="Nome completo" value={name} onChange={(e) => setName(e.target.value)} placeholder="Maria Silva" autoComplete="name" />
            )}
            <Field label="E-mail" type="email" value={email} onChange={(e) => setEmail(e.target.value)} placeholder="maria@email.com" autoComplete="email" />
            <Field
              label="Senha"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Mínimo de 8 caracteres"
              autoComplete={signup ? 'new-password' : 'current-password'}
            />
            {signup && (
              <Field label="Confirmar senha" type="password" value={confirm} onChange={(e) => setConfirm(e.target.value)} placeholder="Repita a senha" autoComplete="new-password" />
            )}
            {!signup && (
              <div className="text-right text-[13px]">
                <Link to="/forgot-password" className="text-forest hover:text-terra">
                  Esqueci minha senha
                </Link>
              </div>
            )}
            {error && <Alert type="error">{error}</Alert>}
            <Button type="submit" disabled={busy} className="mt-1 h-[52px] font-semibold">
              {busy ? 'Aguarde…' : signup ? 'Criar minha conta' : 'Entrar'}
            </Button>
          </form>

          <div className="text-xs leading-normal text-faint">
            Ao continuar, você concorda com os Termos de uso e a Política de privacidade da Ateliê.
          </div>
        </div>
      </div>
    </Container>
  )
}
