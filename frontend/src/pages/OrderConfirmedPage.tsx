import { Link, useParams } from 'react-router-dom'
import type { Order } from '../api/types'
import { Alert, Container, Loading } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import { formatBRL, formatCep, formatDays, SHIPPING_LABEL } from '../lib/format'

export default function OrderConfirmedPage() {
  const { id } = useParams()
  const { data: order, error, loading } = useFetch<Order>(`/api/orders/${id}`)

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

  return (
    <Container width={560} className="flex flex-col items-center gap-4 pt-24 text-center">
      <div className="grid h-[72px] w-[72px] place-items-center rounded-full bg-forest text-[32px] text-cream">✓</div>
      <h1 className="mt-2 font-serif text-[clamp(38px,5vw,52px)] leading-none font-normal">Pedido confirmado</h1>
      <p className="leading-relaxed text-muted">
        Obrigado pela compra! Pedido <strong className="text-ink">#{order.id}</strong> no valor de{' '}
        <strong className="text-ink">{formatBRL(order.total)}</strong>. Enviamos os detalhes para o seu e-mail.
      </p>
      <div className="w-full rounded-[14px] border border-line bg-paper px-5 py-4 text-left text-sm leading-relaxed text-muted">
        <strong className="text-ink">Entrega</strong>
        <br />
        {a.recipient} — {a.street}, {a.number}
        {a.complement ? ` · ${a.complement}` : ''}, {a.neighborhood}, {a.city}/{a.state} · CEP {formatCep(a.cep)}
        <br />
        {SHIPPING_LABEL[order.shippingMethod]} · em até {formatDays(order.shippingDays)} após o envio
      </div>
      <div className="mt-3 flex flex-wrap justify-center gap-3">
        <Link to={`/orders/${order.id}`} className="lift rounded-[10px] bg-ink px-6 py-[13px] text-cream">
          Acompanhar pedido
        </Link>
        <Link to="/" className="lift rounded-[10px] border border-ink px-6 py-[13px]">
          Voltar à loja
        </Link>
      </div>
    </Container>
  )
}
