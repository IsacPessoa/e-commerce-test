import type { MouseEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import type { Dashboard } from '../../api/types'
import SalesChart from '../../components/SalesChart'
import { Alert, Card, EmptyState, Loading, StatusBadge } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import { formatBRL, formatDateTime, variationLabel } from '../../lib/format'

const PERIODS = [7, 30, 90]
const LOW_STOCK_LIMITS = [3, 5, 10, 20]

/** "+12,5%" in green, "-8%" in red; "novo" when the previous period had no sales to compare with. */
function Delta({ pct, value }: { pct: number | null; value: number }) {
  if (pct === null) {
    return <span className="text-xs text-faint">{value > 0 ? 'sem período anterior' : '—'}</span>
  }
  const up = pct >= 0
  return (
    <span className={`text-xs font-semibold ${up ? 'text-forest' : 'text-danger'}`}>
      {up ? '▲' : '▼'} {Math.abs(pct).toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%
      <span className="ml-1 font-normal text-faint">vs. período anterior</span>
    </span>
  )
}

function Stat({ label, value, children }: { label: string; value: string; children?: React.ReactNode }) {
  return (
    <Card className="flex flex-col gap-1 p-5">
      <span className="text-[13px] text-muted">{label}</span>
      <span className="text-[26px] leading-tight font-semibold">{value}</span>
      {children}
    </Card>
  )
}

function ActionLink({
  to,
  count,
  label,
  alert = false,
}: {
  to: string
  count: number
  label: string
  alert?: boolean
}) {
  return (
    <Link
      to={to}
      className={`lift flex items-center justify-between gap-3 rounded-xl border px-4 py-3 text-sm transition-colors hover:border-ink ${
        alert && count > 0 ? 'border-terra bg-terra-soft' : 'border-line bg-paper'
      }`}
    >
      <span>{label}</span>
      <span className={`text-xl font-semibold ${alert && count > 0 ? 'text-terra' : count === 0 ? 'text-faint' : ''}`}>
        {count}
      </span>
    </Link>
  )
}

export default function AdminDashboardPage() {
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const days = PERIODS.find((p) => p === Number(params.get('days'))) ?? 30
  const lowStock = LOW_STOCK_LIMITS.find((p) => p === Number(params.get('lowStock'))) ?? 5

  const { data, error, loading } = useFetch<Dashboard>(`/api/admin/dashboard?days=${days}&lowStock=${lowStock}`)

  function openRow(event: MouseEvent, id: number) {
    if ((event.target as HTMLElement).closest('a, button')) return
    navigate(`/admin/orders/${id}`)
  }

  function change(next: { days?: number; lowStock?: number }) {
    const target = new URLSearchParams()
    const d = next.days ?? days
    const l = next.lowStock ?? lowStock
    if (d !== 30) target.set('days', String(d))
    if (l !== 5) target.set('lowStock', String(l))
    setParams(target)
  }

  const topMax = Math.max(...(data?.topProducts.map((p) => p.units) ?? [0]), 1)

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-serif text-4xl leading-none font-normal">Resumo</h1>
        <div role="group" aria-label="Período" className="flex gap-2">
          {PERIODS.map((p) => (
            <button
              key={p}
              onClick={() => change({ days: p })}
              aria-pressed={days === p}
              className={`cursor-pointer rounded-full border px-3.5 py-1.5 text-sm transition-colors ${
                days === p ? 'border-ink bg-ink text-cream' : 'border-edge text-muted hover:border-ink'
              }`}
            >
              {p} dias
            </button>
          ))}
        </div>
      </div>

      {loading && !data && <Loading />}
      {error && <Alert type="error">{error}</Alert>}

      {data && (
        <>
          <section aria-label="Indicadores" className="grid gap-4 [grid-template-columns:repeat(auto-fit,minmax(210px,1fr))]">
            <Stat label="Vendas hoje" value={formatBRL(data.today.revenue)}>
              <span className="text-xs text-faint">
                {data.today.orders} {data.today.orders === 1 ? 'pedido' : 'pedidos'}
              </span>
            </Stat>
            <Stat label={`Vendas, últimos ${data.days} dias`} value={formatBRL(data.sales.revenue)}>
              <Delta pct={data.sales.revenueChangePct} value={data.sales.revenue} />
            </Stat>
            <Stat label="Pedidos no período" value={String(data.sales.orders)}>
              <Delta pct={data.sales.ordersChangePct} value={data.sales.orders} />
            </Stat>
            <Stat label="Ticket médio" value={formatBRL(data.sales.averageTicket)}>
              <span className="text-xs text-faint">
                {data.newCustomers} {data.newCustomers === 1 ? 'cliente novo' : 'clientes novos'} ·{' '}
                {data.canceledOrders} {data.canceledOrders === 1 ? 'cancelado' : 'cancelados'}
              </span>
            </Stat>
          </section>

          <div className="flex flex-wrap items-start gap-6">
            <Card className="flex min-w-0 flex-[2_1_520px] flex-col gap-3">
              <div className="flex items-baseline justify-between gap-3">
                <h2 className="font-semibold">Vendas por dia</h2>
                <span className="text-xs text-faint">Sem pedidos cancelados · hoje em laranja</span>
              </div>
              {data.sales.orders === 0 ? (
                <div className="py-10 text-center text-sm text-faint">Nenhuma venda nos últimos {data.days} dias.</div>
              ) : (
                <SalesChart daily={data.daily} />
              )}
            </Card>

            <div className="flex min-w-[260px] flex-[1_1_260px] flex-col gap-3">
              <h2 className="font-semibold">Precisa de atenção</h2>
              <ActionLink to="/admin/orders?status=PAID" count={data.pending.toProcess} label="Pagos, a separar" />
              <ActionLink to="/admin/orders?status=PROCESSING" count={data.pending.toShip} label="Em separação, a enviar" />
              <ActionLink to="/admin/orders?status=SHIPPED" count={data.pending.inTransit} label="A caminho do cliente" />
              <div
                className={`rounded-xl px-4 py-3 text-xs ${
                  data.pending.stalled > 0 ? 'bg-terra-soft text-[#a4512d]' : 'bg-sand text-muted'
                }`}
              >
                {data.pending.stalled > 0
                  ? `${data.pending.stalled} ${data.pending.stalled === 1 ? 'pedido está parado' : 'pedidos estão parados'} há mais de 48 horas, esperando separação ou envio.`
                  : 'Nenhum pedido parado há mais de 48 horas.'}
              </div>
            </div>
          </div>

          <div className="flex flex-wrap items-start gap-6">
            <Card className="flex min-w-0 flex-[1_1_380px] flex-col gap-4">
              <h2 className="font-semibold">Mais vendidos</h2>
              {data.topProducts.length === 0 ? (
                <p className="text-sm text-faint">Sem vendas no período.</p>
              ) : (
                <ol className="flex flex-col gap-3">
                  {data.topProducts.map((p, i) => (
                    <li key={p.productId} className="flex flex-col gap-1.5 text-sm">
                      <div className="flex items-baseline justify-between gap-3">
                        <Link to={`/admin/products/${p.productId}`} className="min-w-0 truncate hover:text-terra">
                          <span className="mr-2 text-faint">{i + 1}.</span>
                          {p.name}
                        </Link>
                        <span className="flex-none text-xs text-muted">
                          {p.units} un. · {formatBRL(p.revenue)}
                        </span>
                      </div>
                      <div className="h-1.5 overflow-hidden rounded-full bg-sand">
                        <div className="h-full rounded-full bg-forest" style={{ width: `${(p.units / topMax) * 100}%` }} />
                      </div>
                    </li>
                  ))}
                </ol>
              )}
            </Card>

            <Card className="flex min-w-0 flex-[1_1_380px] flex-col gap-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="font-semibold">
                  Estoque baixo
                  {data.lowStock.total > 0 && <span className="ml-2 font-normal text-faint">({data.lowStock.total})</span>}
                </h2>
                <label className="flex items-center gap-2 text-xs text-muted">
                  até
                  <select
                    value={lowStock}
                    onChange={(e) => change({ lowStock: Number(e.target.value) })}
                    className="rounded-lg border border-edge bg-paper px-2 py-1 text-xs"
                    aria-label="Limite de estoque baixo"
                  >
                    {LOW_STOCK_LIMITS.map((l) => (
                      <option key={l} value={l}>
                        {l} un.
                      </option>
                    ))}
                  </select>
                </label>
              </div>
              {data.lowStock.items.length === 0 ? (
                <p className="text-sm text-faint">Nenhuma variação à venda com {data.lowStock.threshold} unidades ou menos.</p>
              ) : (
                <ul className="divide-y divide-line text-sm">
                  {data.lowStock.items.map((item) => (
                    <li key={item.variationId} className="flex items-center justify-between gap-3 py-2">
                      <Link to={`/admin/products/${item.productId}`} className="min-w-0 hover:text-terra">
                        <span className="block truncate">{item.productName}</span>
                        <span className="block truncate text-xs text-faint">
                          {variationLabel(item.size, item.color)} · {item.sku}
                        </span>
                      </Link>
                      <span
                        className={`flex-none rounded-full px-2.5 py-1 text-xs font-semibold ${
                          item.stock === 0 ? 'bg-danger-soft text-[#9a2f26]' : 'bg-terra-soft text-[#a4512d]'
                        }`}
                      >
                        {item.stock === 0 ? 'Esgotado' : `${item.stock} un.`}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
              {data.lowStock.total > data.lowStock.items.length && (
                <Link to="/admin/products" className="text-xs text-forest underline hover:text-terra">
                  Ver os {data.lowStock.total - data.lowStock.items.length} restantes na lista de produtos
                </Link>
              )}
            </Card>
          </div>

          <Card padded={false} className="overflow-x-auto">
            <div className="flex items-center justify-between px-5 pt-4">
              <h2 className="font-semibold">Últimos pedidos</h2>
              <Link to="/admin/orders" className="text-xs text-forest underline hover:text-terra">
                Ver todos
              </Link>
            </div>
            {data.recentOrders.length === 0 ? (
              <div className="p-5">
                <EmptyState>Nenhum pedido ainda.</EmptyState>
              </div>
            ) : (
              <table className="mt-2 w-full min-w-[640px] text-left text-sm">
                <tbody className="divide-y divide-line">
                  {data.recentOrders.map((o) => (
                    <tr
                      key={o.id}
                      onClick={(e) => openRow(e, o.id)}
                      className="cursor-pointer transition-colors hover:bg-sand/40"
                    >
                      <td className="px-5 py-3 font-medium">
                        <Link to={`/admin/orders/${o.id}`} className="hover:text-terra">
                          #{o.id}
                        </Link>
                      </td>
                      <td className="px-3 py-3 whitespace-nowrap text-muted">{formatDateTime(o.createdAt)}</td>
                      <td className="px-3 py-3">
                        {o.customerName}
                        {o.guest && (
                          <span className="ml-2 rounded-full bg-sand px-2 py-0.5 text-[11px] font-semibold text-muted">
                            Visitante
                          </span>
                        )}
                      </td>
                      <td className="px-3 py-3">
                        <StatusBadge status={o.status} />
                      </td>
                      <td className="px-5 py-3 text-right font-semibold whitespace-nowrap">{formatBRL(o.total)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </Card>
        </>
      )}
    </div>
  )
}
