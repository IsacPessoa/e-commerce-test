import { useState } from 'react'
import { useParams, Link } from 'react-router-dom'
import { api, errorMessage } from '../../api/client'
import type { AdminOrderDetail, OrderStatus } from '../../api/types'
import ProductImage from '../../components/ProductImage'
import TrackingCard from '../../components/TrackingCard'
import { Alert, Breadcrumb, Button, Card, EmptyState, Field, Loading, StatusBadge } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import TrackingForm, { type TrackingValues } from './TrackingForm'
import {
  describePayment,
  formatBRL,
  formatCep,
  formatDateTime,
  NEXT_STATUSES,
  SHIPPING_LABEL,
  STATUS_LABEL,
  variationLabel,
} from '../../lib/format'

export default function AdminOrderPage() {
  const { id } = useParams()
  const { data, error, loading, reload } = useFetch<AdminOrderDetail>(`/api/admin/orders/${id}`)
  const [note, setNote] = useState('')
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)
  const [shipFormOpen, setShipFormOpen] = useState(false) // asks for carrier + code before dispatching
  const [editTracking, setEditTracking] = useState(false)

  async function changeStatus(status: OrderStatus, extra?: Record<string, string | null>) {
    // Marking as shipped is confirmed by submitting the tracking form, so no second prompt there.
    const unpaid = data?.order.status === 'AWAITING_PAYMENT'
    const verb = status === 'CANCELED' ? (unpaid ? 'Cancelar o pedido e devolver o estoque? Nada foi cobrado.' : 'Cancelar o pedido, devolver o estoque e estornar o pagamento?') : `Mudar o status para "${STATUS_LABEL[status]}"? O cliente receberá um e-mail.`
    if (!extra && !window.confirm(verb)) return

    setBusy(true)
    setMessage(null)
    try {
      await api(`/api/admin/orders/${id}/status`, { body: { status, note: note.trim() || null, ...extra } })
      setNote('')
      setShipFormOpen(false)
      setMessage({ type: 'success', text: `Status alterado para ${STATUS_LABEL[status]}.` })
      reload()
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  async function saveTracking(v: TrackingValues) {
    setBusy(true)
    setMessage(null)
    try {
      await api(`/api/admin/orders/${id}/tracking`, {
        method: 'PUT',
        body: { carrier: v.carrier, trackingCode: v.trackingCode, trackingUrl: v.trackingUrl || null },
      })
      setEditTracking(false)
      setMessage({ type: 'success', text: 'Rastreio atualizado.' })
      reload()
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  if (loading && !data) return <Loading />
  if (error && !data) {
    return (
      <EmptyState>
        {error}
        <Link to="/admin/orders" className="text-terra">
          Voltar para os pedidos
        </Link>
      </EmptyState>
    )
  }
  if (!data) return null

  const { order, customerName, customerEmail, guest } = data
  const a = order.shippingAddress
  const next = NEXT_STATUSES[order.status]
  const payment = describePayment(order.payment)

  return (
    <div className="flex flex-col gap-6">
      <Breadcrumb items={[{ label: 'Pedidos', to: '/admin/orders' }, { label: `#${order.id}` }]} />
      <div className="flex flex-wrap items-center gap-4">
        <h1 className="font-serif text-4xl leading-none font-normal">Pedido #{order.id}</h1>
        <StatusBadge status={order.status} />
        <span className="text-sm text-faint">{formatDateTime(order.createdAt)}</span>
      </div>

      <div className="flex flex-wrap items-start gap-6">
        <div className="flex min-w-0 flex-[2_1_480px] flex-col gap-6">
          <Card className="flex flex-col gap-3">
            <h2 className="font-semibold">Atualizar status</h2>
            {next.length === 0 ? (
              <p className="text-sm text-muted">
                Este pedido está {STATUS_LABEL[order.status].toLowerCase()} e não aceita novas mudanças.
              </p>
            ) : (
              <>
                <Field
                  label="Observação para a linha do tempo (opcional)"
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  maxLength={255}
                  hint="Cada mudança envia um e-mail para o cliente."
                />
                <div className="flex flex-wrap gap-2">
                  {next.map((status) => (
                    <Button
                      key={status}
                      variant={status === 'CANCELED' ? 'danger' : 'primary'}
                      size="sm"
                      disabled={busy}
                      onClick={() => (status === 'SHIPPED' ? setShipFormOpen(true) : changeStatus(status))}
                    >
                      {status === 'CANCELED' ? 'Cancelar pedido' : `Marcar como ${STATUS_LABEL[status].toLowerCase()}`}
                    </Button>
                  ))}
                </div>
              </>
            )}
            {shipFormOpen && (
              <TrackingForm
                submitLabel="Confirmar envio"
                busy={busy}
                onCancel={() => setShipFormOpen(false)}
                onSubmit={(v) =>
                  changeStatus('SHIPPED', {
                    carrier: v.carrier,
                    trackingCode: v.trackingCode,
                    trackingUrl: v.trackingUrl || null,
                  })
                }
              />
            )}
            {message && <Alert type={message.type}>{message.text}</Alert>}
          </Card>

          {order.shipment && (
            <div className="flex flex-col gap-3">
              <TrackingCard shipment={order.shipment} />
              {order.status === 'SHIPPED' &&
                (editTracking ? (
                  <TrackingForm
                    initial={order.shipment}
                    submitLabel="Salvar rastreio"
                    busy={busy}
                    onCancel={() => setEditTracking(false)}
                    onSubmit={(v) => saveTracking(v)}
                  />
                ) : (
                  <Button variant="secondary" size="sm" className="self-start" onClick={() => setEditTracking(true)}>
                    Corrigir rastreio
                  </Button>
                ))}
            </div>
          )}

          <Card>
            <h2 className="mb-2 font-semibold">Itens</h2>
            <ul className="divide-y divide-line">
              {order.items.map((item) => (
                <li key={item.sku} className="flex items-center gap-4 py-3 text-sm">
                  <div className="h-16 w-[52px] flex-none overflow-hidden rounded-lg bg-sand-2">
                    <ProductImage seed={item.sku.length} label={item.productName} src={item.imageUrl} />
                  </div>
                  <span className="flex-1">
                    {item.quantity}x{' '}
                    {item.productId ? (
                      <Link to={`/admin/products/${item.productId}`} className="hover:text-terra">
                        {item.productName}
                      </Link>
                    ) : (
                      item.productName
                    )}
                    <span className="block text-xs text-faint">
                      {variationLabel(item.size, item.color)} · {item.sku}
                    </span>
                  </span>
                  <span className="font-medium">{formatBRL(item.subtotal)}</span>
                </li>
              ))}
            </ul>
          </Card>

          <Card>
            <h2 className="mb-3 font-semibold">Linha do tempo</h2>
            <ol className="flex flex-col gap-3 border-l border-edge pl-5">
              {order.timeline.map((event, i) => (
                <li key={i} className="relative text-sm">
                  <span className="absolute top-1.5 -left-[25px] h-2 w-2 rounded-full bg-forest" />
                  <div className="font-medium">{STATUS_LABEL[event.status]}</div>
                  <div className="text-xs text-faint">{formatDateTime(event.at)}</div>
                  {event.note && <div className="text-muted">{event.note}</div>}
                </li>
              ))}
            </ol>
          </Card>
        </div>

        <div className="flex max-w-[380px] flex-[1_1_300px] flex-col gap-6">
          <Card className="text-sm leading-relaxed">
            <h2 className="mb-2 flex items-center gap-2 font-semibold">
              Cliente
              {guest && (
                <span className="rounded-full bg-sand px-2 py-0.5 text-[11px] font-semibold text-muted">
                  Comprou sem conta
                </span>
              )}
            </h2>
            <p>{customerName}</p>
            <a href={`mailto:${customerEmail}`} className="text-forest hover:text-terra">
              {customerEmail}
            </a>
          </Card>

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
          </Card>

          <Card className="text-sm leading-relaxed">
            <h2 className="mb-2 font-semibold">Pagamento</h2>
            <p>
              {payment.how} · {payment.state}
            </p>
            {order.payment.failure && <p className="text-xs text-danger">Última tentativa: {order.payment.failure}</p>}
            {order.payment.transactionId && <p className="text-xs break-all text-faint">{order.payment.transactionId}</p>}
          </Card>
        </div>
      </div>
    </div>
  )
}
