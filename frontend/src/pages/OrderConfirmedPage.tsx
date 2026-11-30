import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import type { Order } from '../api/types'
import PayPanel from '../components/PayPanel'
import { Alert, Container, Loading } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import { formatBRL, formatCep, formatDays, SHIPPING_LABEL } from '../lib/format'

/** `guest`: a visitor's order, read through its signed link (/pedido/:token/confirmado). */
export default function OrderConfirmedPage({ guest = false }: { guest?: boolean }) {
  const { id, token } = useParams()
  const { data: order, error, loading, reload } = useFetch<Order>(guest ? `/api/orders/guest/${token}` : `/api/orders/${id}`)
  const [copied, setCopied] = useState(false)
  const trackingPath = guest ? `/pedido/${token}` : `/orders/${id}`
  const trackingUrl = `${window.location.origin}${trackingPath}`

  async function copyLink() {
    try {
      await navigator.clipboard.writeText(trackingUrl)
      setCopied(true)
    } catch {
      // Clipboard can be blocked; the link is on screen to be selected by hand.
    }
  }

  if (loading && !order) return <Loading />
  if (error && !order) {
    return (
      <Container width={560}>
        <Alert type="error">{error}</Alert>
      </Container>
    )
  }
  if (!order) return null

  const a = order.shippingAddress
  const waiting = order.status === 'AWAITING_PAYMENT'
  const lapsed = order.status === 'CANCELED' && order.payment.status === 'CANCELED'

  return (
    <Container width={waiting ? 720 : 560} className="flex flex-col items-center gap-4 pt-24 text-center">
      <div
        className={`grid h-[72px] w-[72px] place-items-center rounded-full text-[32px] text-cream ${
          waiting ? 'bg-terra' : lapsed ? 'bg-faint' : 'bg-forest'
        }`}
      >
        {waiting ? '…' : lapsed ? '×' : '✓'}
      </div>
      <h1 className="mt-2 font-serif text-[clamp(38px,5vw,52px)] leading-none font-normal">
        {waiting ? 'Falta o pagamento' : lapsed ? 'Pedido cancelado' : 'Pedido confirmado'}
      </h1>
      <p className="leading-relaxed text-muted">
        {waiting ? (
          <>
            Recebemos o pedido <strong className="text-ink">#{order.id}</strong> no valor de{' '}
            <strong className="text-ink">{formatBRL(order.total)}</strong>. Ele só segue para separação depois do pagamento.
          </>
        ) : lapsed ? (
          <>O prazo de pagamento do pedido <strong className="text-ink">#{order.id}</strong> terminou e nada foi cobrado. Os itens voltaram para a loja.</>
        ) : (
          <>
            Obrigado pela compra! Pedido <strong className="text-ink">#{order.id}</strong> no valor de{' '}
            <strong className="text-ink">{formatBRL(order.total)}</strong>.{' '}
            {guest ? 'Enviamos os detalhes e o link de acompanhamento para o e-mail informado.' : 'Enviamos os detalhes para o seu e-mail.'}
          </>
        )}
      </p>
      {waiting && (
        <div className="w-full text-left">
          <PayPanel order={order} onChanged={reload} />
        </div>
      )}
      <div className="w-full rounded-[14px] border border-line bg-paper px-5 py-4 text-left text-sm leading-relaxed text-muted">
        <strong className="text-ink">Entrega</strong>
        <br />
        {a.recipient} — {a.street}, {a.number}
        {a.complement ? ` · ${a.complement}` : ''}, {a.neighborhood}, {a.city}/{a.state} · CEP {formatCep(a.cep)}
        <br />
        {SHIPPING_LABEL[order.shippingMethod]} · em até {formatDays(order.shippingDays)} após o envio
      </div>
      {guest && (
        <div className="w-full rounded-[14px] border border-dashed border-terra bg-terra-soft px-5 py-4 text-left text-sm leading-relaxed">
          <strong>Guarde o link do seu pedido</strong>
          <p className="text-muted">
            Como você comprou sem conta, é por ele que acompanha o pedido ou o cancela. Ele também está no e-mail.
          </p>
          <div className="mt-2 flex items-center gap-2">
            <code className="min-w-0 flex-1 truncate rounded-lg bg-paper px-3 py-2 text-xs">{trackingUrl}</code>
            <button
              onClick={copyLink}
              className="lift cursor-pointer rounded-lg border border-ink px-3 py-2 text-xs font-medium whitespace-nowrap"
            >
              {copied ? 'Copiado ✓' : 'Copiar'}
            </button>
          </div>
        </div>
      )}
      <div className="mt-3 flex flex-wrap justify-center gap-3">
        <Link to={trackingPath} className="lift rounded-[10px] bg-ink px-6 py-[13px] text-cream">
          Acompanhar pedido
        </Link>
        <Link to="/" className="lift rounded-[10px] border border-ink px-6 py-[13px]">
          Voltar à loja
        </Link>
      </div>
    </Container>
  )
}
