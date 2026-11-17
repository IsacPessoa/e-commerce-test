import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import type { Cart } from '../api/types'
import { Alert, Button, Card, Field, Loading, PageTitle } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import { formatBRL, variationLabel } from '../lib/format'

export default function CartPage() {
  const { data: cart, error: loadError, loading, reload } = useFetch<Cart>('/api/cart')
  const [couponCode, setCouponCode] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function run(action: () => Promise<unknown>) {
    setBusy(true)
    setError(null)
    try {
      await action()
      reload()
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  const changeQuantity = (itemId: number, quantity: number) =>
    run(() => api(`/api/cart/items/${itemId}`, { method: 'PATCH', body: { quantity } }))

  const removeItem = (itemId: number) => run(() => api(`/api/cart/items/${itemId}`, { method: 'DELETE' }))

  const applyCoupon = (event: FormEvent) => {
    event.preventDefault()
    return run(async () => {
      await api('/api/cart/coupon', { body: { code: couponCode } })
      setCouponCode('')
    })
  }

  const removeCoupon = () => run(() => api('/api/cart/coupon', { method: 'DELETE' }))

  if (loading && !cart) return <Loading />
  if (loadError) return <Alert type="error">{loadError}</Alert>
  if (!cart) return null

  if (cart.items.length === 0) {
    return (
      <>
        <PageTitle>Cart</PageTitle>
        <Card className="text-center">
          <p className="mb-4 text-slate-600">Your cart is empty.</p>
          <Link to="/" className="text-indigo-600 hover:underline">
            Browse the catalog
          </Link>
        </Card>
      </>
    )
  }

  return (
    <>
      <PageTitle>Cart</PageTitle>
      {error && (
        <div className="mb-4">
          <Alert type="error">{error}</Alert>
        </div>
      )}
      <div className="grid gap-6 lg:grid-cols-[1fr_320px]">
        <Card padded={false} className="h-fit divide-y divide-slate-100">
          {cart.items.map((item) => (
            <div key={item.id} className="flex items-center gap-4 p-4">
              <div className="flex-1">
                <p className="font-medium text-slate-900">{item.productName}</p>
                <p className="text-sm text-slate-500">
                  {variationLabel(item.size, item.color)} · {item.sku} · {formatBRL(item.unitPrice)}
                </p>
              </div>
              <div className="flex items-center gap-1">
                <Button
                  variant="secondary"
                  className="px-2.5 py-1"
                  disabled={busy || item.quantity <= 1}
                  onClick={() => changeQuantity(item.id, item.quantity - 1)}
                  aria-label={`Decrease ${item.sku}`}
                >
                  -
                </Button>
                <span className="w-8 text-center text-sm">{item.quantity}</span>
                <Button
                  variant="secondary"
                  className="px-2.5 py-1"
                  disabled={busy}
                  onClick={() => changeQuantity(item.id, item.quantity + 1)}
                  aria-label={`Increase ${item.sku}`}
                >
                  +
                </Button>
              </div>
              <p className="w-24 text-right font-medium">{formatBRL(item.subtotal)}</p>
              <button
                onClick={() => removeItem(item.id)}
                disabled={busy}
                className="text-sm text-red-600 hover:underline disabled:opacity-50"
              >
                Remove
              </button>
            </div>
          ))}
        </Card>

        <div className="space-y-4">
          <Card>
            <h2 className="mb-3 font-semibold text-slate-900">Coupon</h2>
            {cart.couponCode ? (
              <div className="flex items-center justify-between text-sm">
                <span>
                  <strong>{cart.couponCode}</strong> applied
                </span>
                <button onClick={removeCoupon} disabled={busy} className="text-red-600 hover:underline">
                  Remove
                </button>
              </div>
            ) : (
              <form onSubmit={applyCoupon} className="flex items-end gap-2">
                <Field
                  label="Code"
                  value={couponCode}
                  onChange={(e) => setCouponCode(e.target.value)}
                  placeholder="WELCOME10"
                  className="flex-1"
                />
                <Button type="submit" variant="secondary" disabled={busy || !couponCode.trim()}>
                  Apply
                </Button>
              </form>
            )}
          </Card>

          <Card>
            <dl className="space-y-2 text-sm">
              <div className="flex justify-between">
                <dt>Subtotal</dt>
                <dd>{formatBRL(cart.subtotal)}</dd>
              </div>
              <div className="flex justify-between text-green-700">
                <dt>Discount</dt>
                <dd>- {formatBRL(cart.discount)}</dd>
              </div>
              <div className="flex justify-between border-t border-slate-100 pt-2 text-base font-semibold">
                <dt>Total (before shipping)</dt>
                <dd>{formatBRL(cart.total)}</dd>
              </div>
            </dl>
            <Link to="/checkout" className="mt-4 block">
              <Button className="w-full">Checkout</Button>
            </Link>
          </Card>
        </div>
      </div>
    </>
  )
}
