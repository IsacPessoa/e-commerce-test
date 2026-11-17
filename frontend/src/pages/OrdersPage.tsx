import { Link } from 'react-router-dom'
import type { OrderSummary } from '../api/types'
import { Alert, Card, Container, EmptyState, Loading, PageTitle, StatusBadge } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import { formatBRL, formatDateTime } from '../lib/format'

export default function OrdersPage() {
  const { data, error, loading } = useFetch<OrderSummary[]>('/api/orders')

  return (
    <Container width={1120} className="pt-9">
      <PageTitle>Meus pedidos</PageTitle>
      {loading && !data && <Loading />}
      {error && <Alert type="error">{error}</Alert>}
      {data?.length === 0 && (
        <EmptyState>
          Você ainda não fez nenhum pedido.
          <Link to="/" className="text-terra">
            Explorar produtos
          </Link>
        </EmptyState>
      )}
      <div className="flex flex-col gap-3">
        {data?.map((order) => (
          <Link key={order.id} to={`/orders/${order.id}`} className="block">
            <Card className="flex items-center gap-4 transition-colors hover:border-edge">
              <div className="flex-1">
                <p className="font-semibold">Pedido #{order.id}</p>
                <p className="text-sm text-faint">
                  {formatDateTime(order.createdAt)} · {order.itemCount} {order.itemCount === 1 ? 'item' : 'itens'}
                </p>
              </div>
              <StatusBadge status={order.status} />
              <p className="w-28 text-right font-semibold">{formatBRL(order.total)}</p>
            </Card>
          </Link>
        ))}
      </div>
    </Container>
  )
}
