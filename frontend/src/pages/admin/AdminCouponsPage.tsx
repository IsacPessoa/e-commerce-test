import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, errorMessage } from '../../api/client'
import type { Coupon } from '../../api/types'
import CouponStatusBadge from '../../components/CouponStatusBadge'
import { Alert, Button, Card, EmptyState, Loading } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import { formatBRL, formatDateTime, formatDiscount } from '../../lib/format'

function validity(c: Coupon) {
  if (!c.startsAt && !c.expiresAt) return 'Sem prazo'
  if (c.startsAt && c.expiresAt) return `${formatDateTime(c.startsAt)} → ${formatDateTime(c.expiresAt)}`
  if (c.startsAt) return `A partir de ${formatDateTime(c.startsAt)}`
  return `Até ${formatDateTime(c.expiresAt!)}`
}

export default function AdminCouponsPage() {
  const { data, error, loading, reload } = useFetch<Coupon[]>('/api/admin/coupons')
  const [actionError, setActionError] = useState<string | null>(null)
  const [busyId, setBusyId] = useState<number | null>(null)

  async function toggleActive(coupon: Coupon) {
    setBusyId(coupon.id)
    setActionError(null)
    try {
      await api(`/api/admin/coupons/${coupon.id}/active`, { method: 'PATCH', body: { active: !coupon.active } })
      reload()
    } catch (e) {
      setActionError(errorMessage(e))
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-serif text-4xl leading-none font-normal">Cupons</h1>
        <Link to="/admin/coupons/new">
          <Button>Novo cupom</Button>
        </Link>
      </div>

      {loading && !data && <Loading />}
      {error && <Alert type="error">{error}</Alert>}
      {actionError && <Alert type="error">{actionError}</Alert>}
      {data && data.length === 0 && <EmptyState>Nenhum cupom cadastrado.</EmptyState>}

      {data && data.length > 0 && (
        <Card padded={false} className="overflow-x-auto">
          <table className="w-full min-w-[820px] text-left text-sm">
            <thead className="border-b border-line text-xs tracking-wide text-faint uppercase">
              <tr>
                <th className="px-4 py-3 font-medium">Código</th>
                <th className="px-4 py-3 font-medium">Desconto</th>
                <th className="px-4 py-3 font-medium">Pedido mínimo</th>
                <th className="px-4 py-3 font-medium">Validade</th>
                <th className="px-4 py-3 font-medium">Usos</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3" />
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {data.map((c) => (
                <tr key={c.id} className={c.status === 'ACTIVE' ? '' : 'bg-sand/40 text-muted'}>
                  <td className="px-4 py-3 font-mono text-[13px] font-semibold">
                    <Link to={`/admin/coupons/${c.id}`} className="hover:text-terra">
                      {c.code}
                    </Link>
                  </td>
                  <td className="px-4 py-3 whitespace-nowrap">{formatDiscount(c)}</td>
                  <td className="px-4 py-3 whitespace-nowrap">
                    {c.minOrderValue > 0 ? formatBRL(c.minOrderValue) : '—'}
                  </td>
                  <td className="px-4 py-3 text-xs whitespace-nowrap">{validity(c)}</td>
                  <td className="px-4 py-3 whitespace-nowrap">
                    {c.usedCount}
                    <span className="text-faint"> / {c.maxUses ?? '∞'}</span>
                  </td>
                  <td className="px-4 py-3">
                    <CouponStatusBadge status={c.status} />
                  </td>
                  <td className="px-4 py-3">
                    <div className="flex justify-end gap-2">
                      <Button
                        variant="secondary"
                        size="sm"
                        disabled={busyId === c.id}
                        onClick={() => toggleActive(c)}
                      >
                        {c.active ? 'Desativar' : 'Ativar'}
                      </Button>
                      <Link to={`/admin/coupons/${c.id}`}>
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
