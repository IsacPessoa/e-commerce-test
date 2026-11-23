import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, errorMessage } from '../../api/client'
import type { AdminPromotion, Product } from '../../api/types'
import { useCatalog } from '../../catalog/useCatalog'
import PromotionStatusBadge from '../../components/PromotionStatusBadge'
import { Alert, Breadcrumb, Button, Card, EmptyState, Loading } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import PromotionForm from './PromotionForm'

function useFormData() {
  const products = useFetch<Product[]>('/api/admin/products')
  const catalog = useCatalog()
  return {
    products: products.data ?? [],
    loading: products.loading && !products.data,
    categories: catalog.categories.map((c) => c.name),
    refreshStore: catalog.reload,
  }
}

function EditPromotion({ id }: { id: string }) {
  const navigate = useNavigate()
  const { data: promotion, error, loading, reload } = useFetch<AdminPromotion>(`/api/admin/promotions/${id}`)
  const form = useFormData()
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)

  async function toggleActive() {
    if (!promotion) return
    setBusy(true)
    setMessage(null)
    try {
      await api(`/api/admin/promotions/${promotion.id}/active`, { method: 'PATCH', body: { active: !promotion.active } })
      form.refreshStore()
      reload()
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  async function remove() {
    if (!promotion || !window.confirm(`Excluir a promoção "${promotion.name}"? Os pedidos já feitos não mudam.`)) return
    setBusy(true)
    try {
      await api(`/api/admin/promotions/${promotion.id}`, { method: 'DELETE' })
      form.refreshStore()
      navigate('/admin/promotions')
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
      setBusy(false)
    }
  }

  if ((loading && !promotion) || form.loading) return <Loading />
  if (error && !promotion) {
    return (
      <EmptyState>
        {error}
        <Link to="/admin/promotions" className="text-terra">
          Voltar para as promoções
        </Link>
      </EmptyState>
    )
  }
  if (!promotion) return null

  return (
    <div className="flex flex-col gap-6">
      <Breadcrumb items={[{ label: 'Promoções', to: '/admin/promotions' }, { label: promotion.name }]} />
      <div className="flex flex-wrap items-center gap-4">
        <h1 className="font-serif text-4xl leading-none font-normal">{promotion.name}</h1>
        <PromotionStatusBadge status={promotion.status} />
        <Button variant="secondary" size="sm" disabled={busy} onClick={toggleActive}>
          {promotion.active ? 'Desativar' : 'Ativar'}
        </Button>
      </div>
      {message && <Alert type={message.type}>{message.text}</Alert>}

      <PromotionForm
        key={`${promotion.id}-${promotion.name}-${promotion.discountPercent}-${promotion.startsAt}-${promotion.endsAt}-${promotion.category}-${promotion.products.map((p) => p.id).join(',')}`}
        promotion={promotion}
        products={form.products}
        categories={form.categories}
        onSaved={() => {
          setMessage({ type: 'success', text: 'Promoção salva. Os preços da loja já foram atualizados.' })
          form.refreshStore()
          reload()
        }}
      />

      <Card className="flex max-w-[760px] flex-col gap-3">
        <h2 className="font-semibold">Excluir promoção</h2>
        <p className="text-sm text-muted">
          Os pedidos já feitos guardam o preço e o nome da promoção, então não são afetados. Se for só para parar a
          oferta por um tempo, prefira desativar.
        </p>
        <div>
          <Button variant="danger" size="sm" disabled={busy} onClick={remove}>
            Excluir promoção
          </Button>
        </div>
      </Card>
    </div>
  )
}

export default function AdminPromotionPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const form = useFormData()

  if (id !== undefined) return <EditPromotion key={id} id={id} />
  if (form.loading) return <Loading />

  return (
    <div className="flex flex-col gap-6">
      <Breadcrumb items={[{ label: 'Promoções', to: '/admin/promotions' }, { label: 'Nova promoção' }]} />
      <h1 className="font-serif text-4xl leading-none font-normal">Nova promoção</h1>
      <PromotionForm
        products={form.products}
        categories={form.categories}
        onSaved={(saved) => {
          form.refreshStore()
          navigate(`/admin/promotions/${saved.id}`)
        }}
      />
    </div>
  )
}
