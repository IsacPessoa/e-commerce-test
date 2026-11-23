import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useCart } from '../cart/useCart'
import FreeShippingBar from '../components/FreeShippingBar'
import ProductImage from '../components/ProductImage'
import { PriceTag } from '../components/PromoParts'
import { promoSavings } from '../lib/catalog'
import QuantityPill from '../components/QuantityPill'
import ShippingEstimate from '../components/ShippingEstimate'
import { Alert, Button, Container, EmptyState, Loading } from '../components/ui'
import { formatBRL, variationLabel } from '../lib/format'

export default function CartPage() {
  const navigate = useNavigate()
  const { cart, loading, busy, updateQuantity, removeItem, applyCoupon, removeCoupon } = useCart()
  const [couponCode, setCouponCode] = useState('')
  const [error, setError] = useState<string | null>(null)

  async function act(action: () => Promise<{ ok: boolean; error?: string }>) {
    const result = await action()
    setError(result.ok ? null : (result.error ?? 'Algo deu errado'))
    return result.ok
  }

  async function submitCoupon(event: FormEvent) {
    event.preventDefault()
    if (await act(() => applyCoupon(couponCode))) setCouponCode('')
  }

  const title = (
    <h1 className="mb-7 font-serif text-[clamp(38px,5vw,52px)] leading-none font-normal">Sua sacola</h1>
  )

  if (loading) return <Loading />

  if (!cart || cart.items.length === 0) {
    return (
      <Container width={1120} className="pt-9">
        {title}
        <EmptyState>
          Sua sacola está vazia.
          <Button onClick={() => navigate('/')}>Explorar produtos</Button>
        </EmptyState>
      </Container>
    )
  }

  return (
    <Container width={1120} className="pt-9">
      {title}
      {error && (
        <div className="mb-4">
          <Alert type="error">{error}</Alert>
        </div>
      )}
      <div className="flex flex-wrap items-start gap-10">
        <div className="flex flex-[1_1_520px] flex-col">
          {cart.items.map((item) => (
            <div key={item.id} className="flex items-center gap-[18px] border-b border-line py-[18px]">
              <div className="h-[120px] w-24 flex-none overflow-hidden rounded-xl bg-sand-2">
                <ProductImage seed={item.productVariationId} label={item.productName} src={item.imageUrl} />
              </div>
              <div className="flex min-w-0 flex-1 flex-col gap-1">
                <div className="font-medium">{item.productName}</div>
                <div className="text-[13px] text-faint">{variationLabel(item.size, item.color)}</div>
                <div className="flex flex-wrap items-baseline gap-x-2 text-[13px] text-faint">
                  <PriceTag sale={item.unitPrice} list={item.listPrice} saleClassName="text-[13px] font-medium" />
                  <span>cada</span>
                  {item.promotionName && <span className="text-terra">· {item.promotionName}</span>}
                </div>
                <button
                  onClick={() => act(() => removeItem(item.id))}
                  disabled={busy}
                  className="mt-1 cursor-pointer self-start text-[13px] text-terra hover:opacity-65 disabled:opacity-50"
                >
                  Remover
                </button>
              </div>
              <QuantityPill
                value={item.quantity}
                disabled={busy}
                onChange={(next) => act(() => (next <= 0 ? removeItem(item.id) : updateQuantity(item.id, next)))}
              />
              <div className="w-[100px] text-right font-semibold">{formatBRL(item.subtotal)}</div>
            </div>
          ))}
          <Link to="/" className="mt-5 text-sm text-forest hover:text-terra">
            ← Continuar comprando
          </Link>
        </div>

        <aside className="flex max-w-[380px] flex-[1_1_300px] flex-col gap-3 rounded-2xl border border-line bg-paper p-6">
          <div className="mb-1 text-lg font-semibold">Resumo do pedido</div>
          <FreeShippingBar value={cart.total} />
          <div className="mt-1.5 flex justify-between text-sm text-muted">
            <span>Subtotal</span>
            <span>{formatBRL(cart.subtotal)}</span>
          </div>
          {promoSavings(cart.items) > 0 && (
            <div className="flex justify-between text-sm text-terra">
              <span>Você economizou nas ofertas</span>
              <span>{formatBRL(promoSavings(cart.items))}</span>
            </div>
          )}
          {cart.discount > 0 && (
            <div className="flex justify-between text-sm text-forest">
              <span>Desconto{cart.couponCode ? ` (${cart.couponCode})` : ''}</span>
              <span>− {formatBRL(cart.discount)}</span>
            </div>
          )}

          <ShippingEstimate orderValue={cart.total} />

          {cart.couponCode ? (
            <div className="flex items-center justify-between rounded-[10px] bg-mint px-3 py-2.5 text-sm">
              <span>
                Cupom <strong>{cart.couponCode}</strong> aplicado
              </span>
              <button
                onClick={() => act(() => removeCoupon())}
                disabled={busy}
                className="cursor-pointer text-[13px] text-terra hover:opacity-65"
              >
                Remover
              </button>
            </div>
          ) : (
            <form onSubmit={submitCoupon} className="flex gap-2">
              <input
                value={couponCode}
                onChange={(e) => setCouponCode(e.target.value)}
                placeholder="Cupom de desconto"
                aria-label="Cupom de desconto"
                className="min-w-0 flex-1 rounded-[10px] border border-edge bg-cream px-3 py-2.5 outline-none focus:border-ink"
              />
              <button
                type="submit"
                disabled={busy || !couponCode.trim()}
                className="cursor-pointer rounded-[10px] border border-ink px-3.5 transition-opacity hover:opacity-65 disabled:opacity-40"
              >
                Aplicar
              </button>
            </form>
          )}

          <div className="mt-1 flex justify-between border-t border-line pt-3.5 text-lg font-semibold">
            <span>Total parcial</span>
            <span>{formatBRL(cart.total)}</span>
          </div>
          <div className="-mt-1.5 text-right text-[13px] text-faint">O frete é calculado no pagamento.</div>
          <Button variant="accent" className="mt-2" onClick={() => navigate('/checkout')}>
            Ir para pagamento
          </Button>
        </aside>
      </div>
    </Container>
  )
}
