import { Link } from 'react-router-dom'
import type { OrderSummary } from '../api/types'
import { Alert, Card, Loading, PageTitle, StatusBadge } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import { formatBRL, formatDateTime } from '../lib/format'

export default function OrdersPage() {
  const { data, error, loading } = useFetch<OrderSummary[]>('/api/orders')

  return (
    <>
      <PageTitle>My orders</PageTitle>
      {loading && !data && <Loading />}
      {error && <Alert type="error">{error}</Alert>}
      {data?.length === 0 && (
        <Card className="text-center">
          <p className="mb-4 text-slate-600">You have no orders yet.</p>
          <Link to="/" className="text-indigo-600 hover:underline">
            Browse the catalog
          </Link>
        </Card>
      )}
      <div className="space-y-3">
        {data?.map((order) => (
          <Link key={order.id} to={`/orders/${order.id}`} className="block">
            <Card className="flex items-center gap-4 transition hover:border-indigo-300">
              <div className="flex-1">
                <p className="font-semibold text-slate-900">{order.number}</p>
                <p className="text-sm text-slate-500">
                  {formatDateTime(order.createdAt)} · {order.itemCount} item(s)
                </p>
              </div>
              <StatusBadge status={order.status} />
              <p className="w-28 text-right font-medium">{formatBRL(order.total)}</p>
            </Card>
          </Link>
        ))}
      </div>
    </>
  )
}
