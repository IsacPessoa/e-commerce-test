import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, errorMessage } from '../../api/client'
import type { Coupon } from '../../api/types'
import CouponStatusBadge from '../../components/CouponStatusBadge'
import { Alert, Breadcrumb, Button, Card, EmptyState, Loading } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import CouponForm from './CouponForm'

function EditCoupon({ id }: { id: string }) {
  const navigate = useNavigate()
  const { data: coupon, error, loading, reload } = useFetch<Coupon>(`/api/admin/coupons/${id}`)
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)

  async function toggleActive() {
    if (!coupon) return
    setBusy(true)
    setMessage(null)
    try {
      await api(`/api/admin/coupons/${coupon.id}/active`, { method: 'PATCH', body: { active: !coupon.active } })
      reload()
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  async function remove() {
    if (!coupon || !window.confirm(`Excluir o cupom ${coupon.code}? Isso não pode ser desfeito.`)) return
    setBusy(true)
    setMessage(null)
    try {
      await api(`/api/admin/coupons/${coupon.id}`, { method: 'DELETE' })
      navigate('/admin/coupons')
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
      setBusy(false)
    }
  }

  if (loading && !coupon) return <Loading />
  if (error && !coupon) {
    return (
      <EmptyState>
        {error}
        <Link to="/admin/coupons" className="text-terra">
          Voltar para os cupons
        </Link>
      </EmptyState>
    )
  }
  if (!coupon) return null

  return (
    <div className="flex flex-col gap-6">
      <Breadcrumb items={[{ label: 'Cupons', to: '/admin/coupons' }, { label: coupon.code }]} />
      <div className="flex flex-wrap items-center gap-4">
        <h1 className="font-mono text-3xl leading-none font-semibold">{coupon.code}</h1>
        <CouponStatusBadge status={coupon.status} />
        <Button variant="secondary" size="sm" disabled={busy} onClick={toggleActive}>
          {coupon.active ? 'Desativar' : 'Ativar'}
        </Button>
      </div>
      {message && <Alert type={message.type}>{message.text}</Alert>}

      {/* key: remount with the saved values after each save */}
      <CouponForm
        key={`${coupon.id}-${coupon.discountType}-${coupon.discountValue}-${coupon.minOrderValue}-${coupon.startsAt}-${coupon.expiresAt}-${coupon.maxUses}`}
        coupon={coupon}
        onSaved={() => {
          setMessage({ type: 'success', text: 'Cupom salvo.' })
          reload()
        }}
      />

      <Card className="flex max-w-[720px] flex-col gap-3">
        <h2 className="font-semibold">Excluir cupom</h2>
        {coupon.usedCount > 0 ? (
          <p className="text-sm text-muted">
            {coupon.usedCount === 1
              ? 'Este cupom está em 1 pedido que ainda conta'
              : `Este cupom está em ${coupon.usedCount} pedidos que ainda contam`}
            , então não pode ser excluído. Desative-o para que ninguém mais o use.
          </p>
        ) : (
          <p className="text-sm text-muted">
            Só é possível excluir cupons que não estão em nenhum pedido. Se for só para parar de usar, prefira desativar.
          </p>
        )}
        <div>
          <Button variant="danger" size="sm" disabled={busy || coupon.usedCount > 0} onClick={remove}>
            Excluir cupom
          </Button>
        </div>
      </Card>
    </div>
  )
}

export default function AdminCouponPage() {
  const { id } = useParams()
  const navigate = useNavigate()

  if (id === undefined) {
    return (
      <div className="flex flex-col gap-6">
        <Breadcrumb items={[{ label: 'Cupons', to: '/admin/coupons' }, { label: 'Novo cupom' }]} />
        <h1 className="font-serif text-4xl leading-none font-normal">Novo cupom</h1>
        <CouponForm onSaved={(saved) => navigate(`/admin/coupons/${saved.id}`)} />
      </div>
    )
  }

  return <EditCoupon key={id} id={id} />
}
