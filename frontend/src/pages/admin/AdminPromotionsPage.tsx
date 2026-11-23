import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, errorMessage } from '../../api/client'
import type { AdminPromotion } from '../../api/types'
import { useCatalog } from '../../catalog/useCatalog'
import PromotionStatusBadge from '../../components/PromotionStatusBadge'
import { Alert, Button, Card, EmptyState, Loading } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import { formatDateTime } from '../../lib/format'

function period(p: AdminPromotion) {
  if (!p.startsAt && !p.endsAt) return 'Sem prazo'
  if (p.startsAt && p.endsAt) return `${formatDateTime(p.startsAt)} → ${formatDateTime(p.endsAt)}`
  if (p.startsAt) return `A partir de ${formatDateTime(p.startsAt)}`
  return `Até ${formatDateTime(p.endsAt!)}`
}

function scope(p: AdminPromotion) {
  const parts: string[] = []
  if (p.category) parts.push(`Categoria ${p.category}`)
  if (p.products.length > 0) parts.push(`${p.products.length} ${p.products.length === 1 ? 'produto' : 'produtos'}`)
  return parts.join(' + ')
}

export default function AdminPromotionsPage() {
  const { data, error, loading, reload } = useFetch<AdminPromotion[]>('/api/admin/promotions')
  const catalog = useCatalog()
  const [actionError, setActionError] = useState<string | null>(null)
  const [busyId, setBusyId] = useState<number | null>(null)

  async function toggle(p: AdminPromotion) {
    setBusyId(p.id)
    setActionError(null)
    try {
      await api(`/api/admin/promotions/${p.id}/active`, { method: 'PATCH', body: { active: !p.active } })
      reload()
      catalog.reload() // the storefront shows the new prices right away
    } catch (e) {
      setActionError(errorMessage(e))
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-serif text-4xl leading-none font-normal">Promoções</h1>
        <Link to="/admin/promotions/new">
          <Button>Nova promoção</Button>
        </Link>
      </div>

      {loading && !data && <Loading />}
      {error && <Alert type="error">{error}</Alert>}
      {actionError && <Alert type="error">{actionError}</Alert>}
      {data && data.length === 0 && (
        <EmptyState>
          Nenhuma promoção ainda. Crie uma para dar desconto em produtos ou em uma categoria inteira.
        </EmptyState>
      )}

      {data && data.length > 0 && (
        <Card padded={false} className="overflow-x-auto">
          <table className="w-full min-w-[820px] text-left text-sm">
            <thead className="border-b border-line text-xs tracking-wide text-faint uppercase">
              <tr>
                <th className="px-4 py-3 font-medium">Promoção</th>
                <th className="px-4 py-3 font-medium">Desconto</th>
                <th className="px-4 py-3 font-medium">Vale para</th>
                <th className="px-4 py-3 font-medium">Período</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3" />
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {data.map((p) => (
                <tr key={p.id} className={p.status === 'ACTIVE' ? '' : 'bg-sand/40 text-muted'}>
                  <td className="px-4 py-3 font-medium">
                    <Link to={`/admin/promotions/${p.id}`} className="hover:text-terra">
                      {p.name}
                    </Link>
                  </td>
                  <td className="px-4 py-3 font-semibold whitespace-nowrap">
                    {p.discountPercent.toLocaleString('pt-BR', { maximumFractionDigits: 2 })}%
                  </td>
                  <td className="px-4 py-3 text-xs">{scope(p)}</td>
                  <td className="px-4 py-3 text-xs whitespace-nowrap">{period(p)}</td>
                  <td className="px-4 py-3">
                    <PromotionStatusBadge status={p.status} />
                  </td>
                  <td className="px-4 py-3">
                    <div className="flex justify-end gap-2">
                      <Button variant="secondary" size="sm" disabled={busyId === p.id} onClick={() => toggle(p)}>
                        {p.active ? 'Desativar' : 'Ativar'}
                      </Button>
                      <Link to={`/admin/promotions/${p.id}`}>
                        <Button size="sm">Editar</Button>
                      </Link>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}
    </div>
  )
}
