import type { MouseEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import type { AdminOrderSummary, OrderStatus, Page } from '../../api/types'
import { Alert, Button, Card, EmptyState, Loading, StatusBadge } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import { formatBRL, formatDateTime, STATUS_LABEL } from '../../lib/format'

const STATUSES = Object.keys(STATUS_LABEL) as OrderStatus[]
const PAGE_SIZE = 20

export default function AdminOrdersPage() {
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const status = STATUSES.find((s) => s === params.get('status')) ?? null
  const page = Math.max(0, Number(params.get('page')) || 0)

  const query = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) })
  if (status) query.set('status', status)
  const { data, error, loading } = useFetch<Page<AdminOrderSummary>>(`/api/admin/orders?${query}`)

  // The whole row opens the order (the "#id" text alone was a tiny click target). Real links and buttons inside
  // keep their own behavior, so a click on them does not navigate twice.
  function openRow(event: MouseEvent, id: number) {
    if ((event.target as HTMLElement).closest('a, button')) return
    navigate(`/admin/orders/${id}`)
  }

  function go(next: { status?: OrderStatus | null; page?: number }) {
    const target = new URLSearchParams()
    const nextStatus = next.status === undefined ? status : next.status
    if (nextStatus) target.set('status', nextStatus)
    if (next.page) target.set('page', String(next.page))
    setParams(target)
  }

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-serif text-4xl leading-none font-normal">Pedidos</h1>
        <div role="group" aria-label="Filtrar por status" className="flex flex-wrap gap-2">
          {[null, ...STATUSES].map((s) => (
            <button
              key={s ?? 'all'}
              onClick={() => go({ status: s, page: 0 })}
              aria-pressed={status === s}
              className={`cursor-pointer rounded-full border px-3.5 py-1.5 text-sm transition-colors ${
                status === s ? 'border-ink bg-ink text-cream' : 'border-edge text-muted hover:border-ink'
              }`}
            >
              {s ? STATUS_LABEL[s] : 'Todos'}
            </button>
          ))}
        </div>
      </div>

      {loading && !data && <Loading />}
      {error && <Alert type="error">{error}</Alert>}
      {data && data.content.length === 0 && <EmptyState>Nenhum pedido encontrado.</EmptyState>}

      {data && data.content.length > 0 && (
        <Card padded={false} className="overflow-x-auto">
          <table className="w-full min-w-[720px] text-left text-sm">
            <thead className="border-b border-line text-xs tracking-wide text-faint uppercase">
              <tr>
                <th className="px-4 py-3 font-medium">Pedido</th>
                <th className="px-4 py-3 font-medium">Data</th>
                <th className="px-4 py-3 font-medium">Cliente</th>
                <th className="px-4 py-3 font-medium">Itens</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3 text-right font-medium">Total</th>
                <th className="px-4 py-3" />
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {data.content.map((o) => (
                <tr
                  key={o.id}
                  onClick={(e) => openRow(e, o.id)}
                  className="cursor-pointer transition-colors hover:bg-sand/40"
                >
                  <td className="px-4 py-3 font-medium">
                    <Link to={`/admin/orders/${o.id}`} className="hover:text-terra">
                      #{o.id}
                    </Link>
                  </td>
                  <td className="px-4 py-3 whitespace-nowrap text-muted">{formatDateTime(o.createdAt)}</td>
                  <td className="px-4 py-3">
                    {o.customerName}
                    {o.guest && (
                      <span className="ml-2 rounded-full bg-sand px-2 py-0.5 text-[11px] font-semibold text-muted">
                        Visitante
                      </span>
                    )}
                    <span className="block text-xs text-faint">{o.customerEmail}</span>
                  </td>
                  <td className="px-4 py-3">{o.itemCount}</td>
                  <td className="px-4 py-3">
                    <StatusBadge status={o.status} />
                  </td>
                  <td className="px-4 py-3 text-right font-semibold whitespace-nowrap">{formatBRL(o.total)}</td>
                  <td className="px-4 py-3 text-right">
                    <Link to={`/admin/orders/${o.id}`}>
                      <Button size="sm">Abrir</Button>
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {data && data.totalPages > 1 && (
        <div className="flex items-center justify-between text-sm text-muted">
          <span>
            {data.totalElements} pedidos · página {data.page + 1} de {data.totalPages}
          </span>
          <div className="flex gap-2">
            <Button variant="secondary" size="sm" disabled={data.page === 0} onClick={() => go({ page: data.page - 1 })}>
              Anterior
            </Button>
            <Button
              variant="secondary"
              size="sm"
              disabled={data.page + 1 >= data.totalPages}
              onClick={() => go({ page: data.page + 1 })}
            >
              Próxima
            </Button>
          </div>
        </div>
      )}
    </div>
  )
}
