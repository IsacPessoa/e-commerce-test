import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, errorMessage } from '../../api/client'
import type { Product } from '../../api/types'
import { useCatalog } from '../../catalog/useCatalog'
import ProductImage from '../../components/ProductImage'
import { Alert, Button, Card, EmptyState, Loading } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import { totalStock } from '../../lib/catalog'
import { formatBRL } from '../../lib/format'

export default function AdminProductsPage() {
  const { data, error, loading, reload } = useFetch<Product[]>('/api/admin/products')
  const catalog = useCatalog()
  const [query, setQuery] = useState('')
  const [actionError, setActionError] = useState<string | null>(null)
  const [busyId, setBusyId] = useState<number | null>(null)

  const products = useMemo(() => {
    const term = query.trim().toLowerCase()
    return (data ?? []).filter(
      (p) => !term || p.name.toLowerCase().includes(term) || (p.category ?? '').toLowerCase().includes(term),
    )
  }, [data, query])

  async function toggleActive(product: Product) {
    setBusyId(product.id)
    setActionError(null)
    try {
      await api(`/api/admin/products/${product.id}/active`, { method: 'PATCH', body: { active: !product.active } })
      reload()
      catalog.reload()
    } catch (e) {
      setActionError(errorMessage(e))
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-serif text-4xl leading-none font-normal">Produtos</h1>
        <div className="flex items-center gap-3">
          <input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Filtrar por nome ou categoria"
            aria-label="Filtrar produtos"
            className="w-64 rounded-full border border-edge bg-paper px-4 py-2.5 text-sm outline-none focus:border-ink"
          />
          <Link to="/admin/products/new">
            <Button>Novo produto</Button>
          </Link>
        </div>
      </div>

      {loading && !data && <Loading />}
      {error && <Alert type="error">{error}</Alert>}
      {actionError && <Alert type="error">{actionError}</Alert>}
      {data && products.length === 0 && <EmptyState>Nenhum produto encontrado.</EmptyState>}

      {products.length > 0 && (
        <Card padded={false} className="overflow-x-auto">
          <table className="w-full min-w-[720px] text-left text-sm">
            <thead className="border-b border-line text-xs tracking-wide text-faint uppercase">
              <tr>
                <th className="px-4 py-3 font-medium">Produto</th>
                <th className="px-4 py-3 font-medium">Preço</th>
                <th className="px-4 py-3 font-medium">Estoque</th>
                <th className="px-4 py-3 font-medium">Fotos</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3" />
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {products.map((p) => {
                const stock = totalStock(p)
                const prices = p.variations.map((v) => v.price)
                const min = prices.length ? Math.min(...prices) : p.basePrice
                const max = prices.length ? Math.max(...prices) : p.basePrice
                return (
                  <tr key={p.id} className={p.active ? '' : 'bg-sand/40 text-muted'}>
                    <td className="px-4 py-3">
                      <Link to={`/admin/products/${p.id}`} className="flex items-center gap-3 hover:text-terra">
                        <div className="h-14 w-11 flex-none overflow-hidden rounded-lg bg-sand-2">
                          <ProductImage seed={p.id} label={p.name} src={p.images[0]?.url} alt={p.images[0]?.alt} />
                        </div>
                        <span>
                          <span className="block font-medium">{p.name}</span>
                          <span className="block text-xs text-faint">
                            {p.category || 'Sem categoria'} · {p.variations.length}{' '}
                            {p.variations.length === 1 ? 'variação' : 'variações'}
                          </span>
                          {p.promotion && (
                            <span className="mt-0.5 inline-block rounded-full bg-terra-soft px-2 py-0.5 text-[11px] font-semibold text-[#a4512d]">
                              −{p.promotion.discountPercent.toLocaleString('pt-BR', { maximumFractionDigits: 1 })}% ·{' '}
                              {p.promotion.name}
                            </span>
                          )}
                        </span>
                      </Link>
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap">
                      {min === max ? formatBRL(min) : `${formatBRL(min)} – ${formatBRL(max)}`}
                    </td>
                    <td className={`px-4 py-3 ${stock === 0 ? 'font-semibold text-danger' : ''}`}>
                      {stock === 0 ? 'Esgotado' : `${stock} un.`}
                    </td>
                    <td className="px-4 py-3">{p.images.length === 0 ? <span className="text-terra">Sem foto</span> : p.images.length}</td>
                    <td className="px-4 py-3">
                      <span
                        className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                          p.active ? 'bg-mint text-forest' : 'bg-sand text-muted'
                        }`}
                      >
                        {p.active ? 'Ativo' : 'Inativo'}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex justify-end gap-2">
                        <Button
                          variant="secondary"
                          size="sm"
                          disabled={busyId === p.id}
                          onClick={() => toggleActive(p)}
                        >
                          {p.active ? 'Desativar' : 'Ativar'}
                        </Button>
                        <Link to={`/admin/products/${p.id}`}>
                          <Button size="sm">Editar</Button>
                        </Link>
                      </div>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </Card>
      )}
    </div>
  )
}
