import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import type { Order, OrderStatus } from '../api/types'
import { useAuth } from '../auth/useAuth'
import ProductImage from '../components/ProductImage'
import { Alert, Breadcrumb, Button, Card, Container, Loading, StatusBadge } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import {
  formatBRL,
  formatCep,
  formatDateTime,
  formatDays,
  SHIPPING_LABEL,
  STATUS_LABEL,
  variationLabel,
} from '../lib/format'

const ADMIN_ACTIONS: OrderStatus[] = ['PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELED']

function AdminPanel({ orderId, onChanged }: { orderId: number; onChanged: () => void }) {
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)

  async function changeStatus(status: OrderStatus) {
    setBusy(true)
    setMessage(null)
    try {
      await api(`/api/admin/orders/${orderId}/status`, {
        body: { status, note: `Alterado para "${STATUS_LABEL[status]}" por um administrador` },
      })
      setMessage({ type: 'success', text: `Status alterado para ${STATUS_LABEL[status]}` })
      onChanged()
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  return (
    <Card className="border-dashed border-terra bg-terra-soft">
      <h2 className="mb-1 font-semibold">Administração: atualizar status</h2>
      <p className="mb-3 text-xs text-muted">Cada mudança envia um e-mail para o cliente.</p>
      <div className="flex flex-wrap gap-2">
        {ADMIN_ACTIONS.map((status) => (
          <Button
            key={status}
            variant={status === 'CANCELED' ? 'danger' : 'secondary'}
            className="px-4 py-2 text-sm"
            disabled={busy}
            onClick={() => changeStatus(status)}
          >
            {STATUS_LABEL[status]}
          </Button>
        ))}
      </div>
      {message && (
        <div className="mt-3">
          <Alert type={message.type}>{message.text}</Alert>
        </div>
      )}
    </Card>
  )
}

export default function OrderDetailPage() {
  const { id } = useParams()
  const { isAdmin } = useAuth()
  const { data: order, error, loading, reload } = useFetch<Order>(`/api/orders/${id}`)
  const [cancelError, setCancelError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function cancel() {
    if (!window.confirm('Cancelar este pedido? O pagamento será estornado.')) return
    setBusy(true)
    setCancelError(null)
    try {
      await api(`/api/orders/${id}/cancel`, { method: 'POST' })
      reload()
    } catch (e) {
      setCancelError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  if (loading && !order) return <Loading />
  if (error && !order) {
    return (
      <Container width={1120}>
        <Alert type="error">{error}</Alert>
        <Link to="/orders" className="mt-4 block text-sm text-forest hover:text-terra">
          ← Voltar para meus pedidos
        </Link>
      </Container>
    )
  }
  if (!order) return null

  const cancelable = order.status === 'PAID' || order.status === 'PROCESSING'
  const a = order.shippingAddress

  return (
    <Container width={1120} className="pt-9">
      <Breadcrumb items={[{ label: 'Meus pedidos', to: '/orders' }, { label: `Pedido #${order.id}` }]} />
      <div className="mb-1 flex items-end justify-between gap-4">
        <h1 className="font-serif text-[clamp(38px,5vw,52px)] leading-none font-normal">Pedido #{order.id}</h1>
        <StatusBadge status={order.status} />
      </div>
      <p className="mb-7 text-sm text-faint">Feito em {formatDateTime(order.createdAt)}</p>

      <div className="flex flex-wrap items-start gap-8">
        <div className="flex flex-[1_1_520px] flex-col gap-6">
          <Card>
            <h2 className="mb-3 font-semibold">Itens</h2>
            <ul className="divide-y divide-line">
              {order.items.map((item) => (
                <li key={item.sku} className="flex items-center gap-4 py-3 text-sm">
                  <div className="h-16 w-[52px] flex-none overflow-hidden rounded-lg bg-sand-2">
                    <ProductImage seed={item.sku.length} label={item.productName} src={item.imageUrl} />
                  </div>
                  <span className="flex-1">
                    {item.quantity}x {item.productName}
                    <span className="block text-xs text-faint">
                      {variationLabel(item.size, item.color)} · {item.sku} · {formatBRL(item.unitPrice)} cada
                    </span>
                  </span>
                  <span className="font-medium">{formatBRL(item.subtotal)}</span>
                </li>
              ))}
            </ul>
          </Card>

          <Card>
            <h2 className="mb-5 font-semibold">Acompanhamento</h2>
            <ol className="flex flex-col gap-5 border-l-2 border-line pl-6">
              {order.timeline.map((event, index) => (
                <li key={`${event.status}-${index}`} className="relative">
                  <span className="absolute top-1 -left-[31px] h-3 w-3 rounded-full bg-forest ring-4 ring-paper" />
                  <p className="text-sm font-medium">{STATUS_LABEL[event.status]}</p>
                  <p className="text-xs text-faint">{formatDateTime(event.at)}</p>
                  {event.note && <p className="mt-0.5 text-sm text-muted">{event.note}</p>}
                </li>
              ))}
            </ol>
          </Card>

          {isAdmin && <AdminPanel orderId={order.id} onChanged={reload} />}
        </div>

        <div className="flex max-w-[380px] flex-[1_1_300px] flex-col gap-6">
          <Card>
            <dl className="flex flex-col gap-1.5 text-sm">
              <div className="flex justify-between text-muted">
                <dt>Subtotal</dt>
                <dd>{formatBRL(order.subtotal)}</dd>
              </div>
              {order.discount > 0 && (
                <div className="flex justify-between text-forest">
                  <dt>Desconto{order.couponCode ? ` (${order.couponCode})` : ''}</dt>
                  <dd>− {formatBRL(order.discount)}</dd>
                </div>
              )}
              <div className="flex justify-between text-muted">
                <dt>Frete ({SHIPPING_LABEL[order.shippingMethod]})</dt>
                <dd>{order.shippingPrice === 0 ? 'Grátis' : formatBRL(order.shippingPrice)}</dd>
              </div>
              <div className="flex justify-between border-t border-line pt-3 text-lg font-semibold">
                <dt>Total</dt>
                <dd>{formatBRL(order.total)}</dd>
              </div>
            </dl>
          </Card>

          <Card className="text-sm leading-relaxed">
            <h2 className="mb-2 font-semibold">Entrega</h2>
            <p>{a.recipient}</p>
            <p>
              {a.street}, {a.number}
              {a.complement ? ` · ${a.complement}` : ''}
            </p>
            <p>
              {a.neighborhood} · {a.city}/{a.state}
            </p>
            <p>CEP {formatCep(a.cep)}</p>
            <p className="mt-2 text-faint">Em até {formatDays(order.shippingDays)} após o envio</p>
          </Card>

          <Card className="text-sm">
            <h2 className="mb-2 font-semibold">Pagamento</h2>
            <p>
              {order.payment.cardBrand} com final {order.payment.cardLast4}
            </p>
            <p className="text-xs break-all text-faint">{order.payment.transactionId}</p>
          </Card>

          {cancelError && <Alert type="error">{cancelError}</Alert>}
          {cancelable && (
            <Button variant="danger" disabled={busy} onClick={cancel}>
              {busy ? 'Cancelando...' : 'Cancelar pedido'}
            </Button>
          )}
        </div>
      </div>
    </Container>
  )
}
