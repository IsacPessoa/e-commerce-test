import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import type { Product } from '../api/types'
import { Alert, Button, Card, Loading, PageTitle } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import { formatBRL, variationLabel } from '../lib/format'

function ProductCard({ product }: { product: Product }) {
  const variations = product.variations.filter((v) => v.active)
  const [variationId, setVariationId] = useState<number | undefined>(variations[0]?.id)
  const [quantity, setQuantity] = useState(1)
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)

  const selected = variations.find((v) => v.id === variationId)

  async function addToCart() {
    if (!selected) return
    setBusy(true)
    setMessage(null)
    try {
      await api('/api/cart/items', { body: { productVariationId: selected.id, quantity } })
      setMessage({ type: 'success', text: 'Added to cart' })
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  return (
    <Card className="flex flex-col gap-3">
      <div>
        {product.category && <p className="text-xs font-medium uppercase tracking-wide text-indigo-600">{product.category}</p>}
        <h2 className="text-lg font-semibold text-slate-900">{product.name}</h2>
        {product.description && <p className="text-sm text-slate-600">{product.description}</p>}
      </div>

      {variations.length === 0 ? (
        <p className="text-sm text-slate-500">Unavailable</p>
      ) : (
        <>
          <select
            value={variationId}
            onChange={(e) => setVariationId(Number(e.target.value))}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            aria-label={`Variation of ${product.name}`}
          >
            {variations.map((v) => (
              <option key={v.id} value={v.id} disabled={v.stockQuantity === 0}>
                {variationLabel(v.size, v.color)} - {formatBRL(v.price)}
                {v.stockQuantity === 0 ? ' (out of stock)' : ` (${v.stockQuantity} in stock)`}
              </option>
            ))}
          </select>

          <div className="flex items-center gap-2">
            <input
              type="number"
              min={1}
              value={quantity}
              onChange={(e) => setQuantity(Math.max(1, Number(e.target.value)))}
              className="w-20 rounded-lg border border-slate-300 px-3 py-2 text-sm"
              aria-label="Quantity"
            />
            <Button onClick={addToCart} disabled={busy || !selected || selected.stockQuantity === 0} className="flex-1">
              {busy ? 'Adding...' : `Add to cart${selected ? ` - ${formatBRL(selected.price * quantity)}` : ''}`}
            </Button>
          </div>
        </>
      )}

      {message && <Alert type={message.type}>{message.text}</Alert>}
    </Card>
  )
}

export default function CatalogPage() {
  const { data, error, loading } = useFetch<Product[]>('/api/products')

  return (
    <>
      <PageTitle
        aside={
          <Link to="/cart" className="text-sm text-indigo-600 hover:underline">
            Go to cart
          </Link>
        }
      >
        Catalog
      </PageTitle>
      {loading && <Loading />}
      {error && <Alert type="error">{error}</Alert>}
      {data && data.length === 0 && <Alert>No products yet.</Alert>}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {data?.filter((p) => p.active).map((product) => <ProductCard key={product.id} product={product} />)}
      </div>
    </>
  )
}
