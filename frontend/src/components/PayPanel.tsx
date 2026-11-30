import { QRCodeSVG } from 'qrcode.react'
import { lazy, Suspense, useEffect, useState } from 'react'
import { api, errorMessage } from '../api/client'
import type { Order, PaymentConfig } from '../api/types'
import { useFetch } from '../hooks/useFetch'
import { formatBRL } from '../lib/format'
import { Countdown } from './PromoParts'
import { Alert, Button, Card, Loading } from './ui'

// Stripe.js is only fetched when a card actually has to be paid on Stripe.
const StripeCardForm = lazy(() => import('./StripeCardForm'))

/**
 * What an unpaid order needs from the customer: the Pix code to pay, or the card to confirm. The server learns the
 * result from the payment provider, not from this page, so the page just asks again every few seconds and the
 * order flips to "paid" by itself.
 */
export default function PayPanel({ order, onChanged }: { order: Order; onChanged: () => void }) {
  const config = useFetch<PaymentConfig>('/api/payments/config')
  const payment = order.payment

  useEffect(() => {
    const id = setInterval(onChanged, 3000)
    return () => clearInterval(id)
  }, [onChanged])

  return (
    <Card className="flex flex-col gap-4">
      <div>
        <h2 className="font-semibold">{payment.method === 'PIX' ? 'Pague com Pix' : 'Pague com cartão'}</h2>
        <p className="text-sm leading-relaxed text-muted">
          Seus itens estão reservados
          {payment.expiresAt && (
            <>
              {' '}
              por mais <Countdown endsAt={payment.expiresAt} onEnd={onChanged} />
            </>
          )}
          . Depois disso o pedido é cancelado e o estoque volta para a loja.
        </p>
      </div>

      {payment.method === 'PIX' && payment.pixCode && (
        <PixPayment order={order} provider={config.data?.provider} onChanged={onChanged} />
      )}

      {payment.method === 'CARD' && config.loading && !config.data && <Loading />}
      {payment.method === 'CARD' && config.data?.provider === 'STRIPE' && payment.clientSecret && config.data.publishableKey && (
        <Suspense fallback={<Loading />}>
          <StripeCardForm
            publishableKey={config.data.publishableKey}
            clientSecret={payment.clientSecret}
            total={order.total}
            failure={payment.failure}
            onSubmitted={onChanged}
          />
        </Suspense>
      )}
    </Card>
  )
}

function PixPayment({ order, provider, onChanged }: { order: Order; provider?: PaymentConfig['provider']; onChanged: () => void }) {
  const [copied, setCopied] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const code = order.payment.pixCode ?? ''

  async function copy() {
    try {
      await navigator.clipboard.writeText(code)
      setCopied(true)
    } catch {
      // Clipboard can be blocked; the code is on screen to be selected by hand.
    }
  }

  // Only the simulated provider offers this: it plays the part of the bank so the whole flow can be seen without one.
  async function simulatePayment() {
    setBusy(true)
    setError(null)
    try {
      await api(`/api/payments/fake/${order.payment.transactionId}/pay`, { method: 'POST' })
      onChanged()
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="flex flex-col items-center gap-4 sm:flex-row sm:items-start">
      <div className="rounded-xl border border-line bg-white p-3">
        <QRCodeSVG value={code} size={176} aria-label="QR Code do Pix" />
      </div>
      <div className="flex min-w-0 flex-1 flex-col gap-3 self-stretch">
        <div className="text-sm text-muted">
          Valor: <strong className="text-ink">{formatBRL(order.total)}</strong>. Abra o app do seu banco, escolha Pix e
          escaneie o QR Code, ou use o código copia e cola:
        </div>
        <code className="max-h-24 overflow-auto rounded-lg bg-sand-2 px-3 py-2 text-xs leading-relaxed break-all">{code}</code>
        <div>
          <Button type="button" variant="secondary" onClick={copy}>
            {copied ? 'Código copiado ✓' : 'Copiar código'}
          </Button>
        </div>
        {provider === 'FAKE' && (
          <div className="rounded-xl border border-dashed border-terra bg-terra-soft px-4 py-3 text-sm">
            <strong>Ambiente de demonstração</strong>
            <p className="mb-2 text-muted">Nenhum banco real é consultado. Este botão faz o papel do banco confirmando o Pix.</p>
            <Button type="button" variant="accent" disabled={busy} onClick={simulatePayment}>
              {busy ? 'Confirmando…' : 'Simular pagamento do Pix'}
            </Button>
            {error && <Alert type="error">{error}</Alert>}
          </div>
        )}
      </div>
    </div>
  )
}
