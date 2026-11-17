import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import type { Order, OrderStatus } from '../api/types'
import { Alert, Button, Card, Field, Loading, PageTitle, StatusBadge } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import { formatBRL, formatCep, formatDateTime, STATUS_LABEL, variationLabel } from '../lib/format'

const OPERATOR_ACTIONS: OrderStatus[] = ['PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELED']

function OperatorPanel({ orderId, onChanged }: { orderId: number; onChanged: () => void }) {
  const [key, setKey] = useState('dev-operator-key-change-me')
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)

  async function changeStatus(status: OrderStatus) {
    setBusy(true)
    setMessage(null)
    try {
      await api(`/api/admin/orders/${orderId}/status`, {
        body: { status, note: `Set to ${status} from the dev panel` },
        headers: { 'X-Operator-Key': key },
        keepSessionOn401: true,
      })
      setMessage({ type: 'success', text: `Status changed to ${STATUS_LABEL[status]}` })
      onChanged()
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  return (
    <Card className="border-dashed border-amber-300 bg-amber-50">
      <h2 className="mb-1 font-semibold text-amber-900">Operator tools (dev only)</h2>
      <p className="mb-3 text-xs text-amber-800">
        Simulates the store moving the order forward. Each change sends a status email to Mailpit.
      </p>
      <Field label="X-Operator-Key" value={key} onChange={(e) => setKey(e.target.value)} className="mb-3" />
      <div className="flex flex-wrap gap-2">
        {OPERATOR_ACTIONS.map((status) => (
          <Button
            key={status}
            variant={status === 'CANCELED' ? 'danger' : 'secondary'}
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
  const { data: order, error, loading, reload } = useFetch<Order>(`/api/orders/${id}`)
  const [cancelError, setCancelError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function cancel() {
    if (!window.confirm('Cancel this order? The payment will be refunded.')) return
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
      <>
        <Alert type="error">{error}</Alert>
        <Link to="/orders" className="mt-4 block text-sm text-indigo-600 hover:underline">
          Back to orders
        </Link>
      </>
    )
  }
  if (!order) return null

  const cancelable = order.status === 'PAID' || order.status === 'PROCESSING'
  const a = order.shippingAddress

  return (
    <>
      <PageTitle aside={<StatusBadge status={order.status} />}>{order.number}</PageTitle>
      <p className="-mt-4 mb-6 text-sm text-slate-500">Placed on {formatDateTime(order.createdAt)}</p>

      <div className="grid gap-6 lg:grid-cols-[1fr_340px]">
        <div className="space-y-6">
          <Card>
            <h2 className="mb-3 font-semibold text-slate-900">Items</h2>
            <ul className="divide-y divide-slate-100 text-sm">
              {order.items.map((item) => (
                <li key={item.sku} className="flex justify-between gap-3 py-2">
                  <span>
                    {item.quantity}x {item.productName}
                    <span className="block text-xs text-slate-500">
                      {variationLabel(item.size, item.color)} · {item.sku} · {formatBRL(item.unitPrice)} each
                    </span>
                  </span>
                  <span>{formatBRL(item.subtotal)}</span>
                </li>
              ))}
            </ul>
          </Card>

          <Card>
            <h2 className="mb-4 font-semibold text-slate-900">Tracking</h2>
            <ol className="space-y-4 border-l-2 border-slate-200 pl-5">
              {order.timeline.map((event, index) => (
                <li key={`${event.status}-${index}`} className="relative">
                  <span className="absolute -left-[27px] top-1 h-3 w-3 rounded-full bg-indigo-500 ring-4 ring-white" />
                  <p className="text-sm font-medium text-slate-900">{STATUS_LABEL[event.status]}</p>
                  <p className="text-xs text-slate-500">{formatDateTime(event.at)}</p>
                  {event.note && <p className="mt-0.5 text-sm text-slate-600">{event.note}</p>}
                </li>
              ))}
            </ol>
          </Card>

          {import.meta.env.DEV && <OperatorPanel orderId={order.id} onChanged={reload} />}
        </div>

        <div className="space-y-6">
          <Card>
            <dl className="space-y-1 text-sm">
              <div className="flex justify-between">
                <dt>Subtotal</dt>
                <dd>{formatBRL(order.subtotal)}</dd>
              </div>
              <div className="flex justify-between text-green-700">
                <dt>Discount{order.couponCode ? ` (${order.couponCode})` : ''}</dt>
                <dd>- {formatBRL(order.discount)}</dd>
              </div>
              <div className="flex justify-between">
                <dt>Shipping ({order.shippingMethod === 'ECONOMICO' ? 'Economy' : 'Express'})</dt>
                <dd>{order.shippingPrice === 0 ? 'Free' : formatBRL(order.shippingPrice)}</dd>
              </div>
              <div className="flex justify-between border-t border-slate-100 pt-2 text-base font-semibold">
                <dt>Total</dt>
                <dd>{formatBRL(order.total)}</dd>
              </div>
            </dl>
          </Card>

          <Card className="text-sm">
            <h2 className="mb-2 font-semibold text-slate-900">Delivery</h2>
            <p>{a.recipient}</p>
            <p>
              {a.street}, {a.number}
              {a.complement ? ` - ${a.complement}` : ''}
            </p>
            <p>
              {a.neighborhood} · {a.city}/{a.state}
            </p>
            <p>CEP {formatCep(a.cep)}</p>
            <p className="mt-2 text-slate-500">Estimated: {order.shippingDays} day(s) after dispatch</p>
          </Card>

          <Card className="text-sm">
            <h2 className="mb-2 font-semibold text-slate-900">Payment</h2>
            <p>
              {order.payment.cardBrand} ending in {order.payment.cardLast4}
            </p>
            <p className="break-all text-xs text-slate-500">{order.payment.transactionId}</p>
          </Card>

          {cancelError && <Alert type="error">{cancelError}</Alert>}
          {cancelable && (
            <Button variant="danger" className="w-full" disabled={busy} onClick={cancel}>
              {busy ? 'Canceling...' : 'Cancel order'}
            </Button>
          )}
        </div>
      </div>
    </>
  )
}
