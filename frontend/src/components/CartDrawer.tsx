import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'
import { formatBRL, variationLabel } from '../lib/format'
import FreeShippingBar from './FreeShippingBar'
import ProductImage from './ProductImage'
import QuantityPill from './QuantityPill'
import { Alert, Button } from './ui'

export default function CartDrawer() {
  const { token } = useAuth()
  const { cart, count, drawerOpen, closeDrawer, justAdded, updateQuantity, removeItem, busy } = useCart()
  const navigate = useNavigate()
  const location = useLocation()
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!drawerOpen) return
    const onKey = (event: KeyboardEvent) => event.key === 'Escape' && closeDrawer()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [drawerOpen, closeDrawer])

  if (!drawerOpen) return null

  const go = (path: string) => {
    closeDrawer()
    navigate(path)
  }

  async function act(action: () => Promise<{ ok: boolean; error?: string }>) {
    const result = await action()
    setError(result.ok ? null : (result.error ?? 'Algo deu errado'))
  }

  return (
    <>
      <div onClick={closeDrawer} className="animate-fade-in fixed inset-0 z-40 bg-ink/35" />
      <aside
        role="dialog"
        aria-label="Sacola"
        className="animate-slide-in fixed top-0 right-0 bottom-0 z-[41] flex w-[min(420px,100vw)] flex-col bg-cream shadow-[-12px_0_40px_rgba(34,48,42,.15)]"
      >
        <div className="flex items-center justify-between border-b border-line px-6 py-5">
          <div className="font-serif text-[28px] whitespace-nowrap">Sacola ({count})</div>
          <button
            onClick={closeDrawer}
            aria-label="Fechar sacola"
            className="h-10 w-10 cursor-pointer text-[22px] transition-colors hover:bg-sand-2"
          >
            ×
          </button>
        </div>

        {!token ? (
          <div className="flex flex-1 flex-col items-center justify-center gap-4 px-8 text-center text-muted">
            <p>Entre na sua conta para ver e montar a sua sacola.</p>
            <Button onClick={() => go(`/login?next=${encodeURIComponent(location.pathname)}`)}>Entrar</Button>
          </div>
        ) : (
          <>
            {justAdded && (
              <div className="animate-fade-up mx-6 mt-4 rounded-[10px] bg-mint px-3.5 py-2.5 text-[13px] font-medium text-forest">
                ✓ Produto adicionado à sacola
              </div>
            )}
            {cart && cart.items.length > 0 && (
              <div className="px-6 pt-4">
                <FreeShippingBar value={cart.total} />
              </div>
            )}
            <div className="flex-1 overflow-x-hidden overflow-y-auto px-6 py-2">
              {error && (
                <div className="my-2">
                  <Alert type="error">{error}</Alert>
                </div>
              )}
              {(!cart || cart.items.length === 0) && (
                <div className="py-12 text-center text-faint">Sua sacola está vazia.</div>
              )}
              {cart?.items.map((item) => (
                <div key={item.id} className="flex min-w-0 gap-3.5 border-b border-line py-4">
                  <div className="h-[95px] w-[76px] flex-none overflow-hidden rounded-[10px] bg-sand-2">
                    <ProductImage seed={item.productVariationId} label={item.productName} src={item.imageUrl} />
                  </div>
                  <div className="flex min-w-0 flex-1 flex-col gap-1">
                    <div className="flex justify-between gap-2">
                      <span className="text-sm font-medium">{item.productName}</span>
                      <span className="text-sm font-semibold">{formatBRL(item.subtotal)}</span>
                    </div>
                    <div className="text-[13px] text-faint">{variationLabel(item.size, item.color)}</div>
                    <div className="mt-auto flex items-center justify-between">
                      <QuantityPill
                        size="sm"
                        value={item.quantity}
                        disabled={busy}
                        onChange={(next) =>
                          act(() => (next <= 0 ? removeItem(item.id) : updateQuantity(item.id, next)))
                        }
                      />
                      <button
                        onClick={() => act(() => removeItem(item.id))}
                        disabled={busy}
                        className="cursor-pointer text-[13px] text-terra hover:opacity-65 disabled:opacity-50"
                      >
                        Remover
                      </button>
                    </div>
                  </div>
                </div>
              ))}
            </div>
            <div className="flex flex-col gap-2.5 border-t border-line bg-paper px-6 py-5">
              {cart && cart.discount > 0 && (
                <div className="flex justify-between text-sm text-forest">
                  <span>Desconto{cart.couponCode ? ` (${cart.couponCode})` : ''}</span>
                  <span>− {formatBRL(cart.discount)}</span>
                </div>
              )}
              <div className="flex justify-between text-[17px] font-semibold">
                <span>Subtotal</span>
                <span>{formatBRL(cart?.total ?? 0)}</span>
              </div>
              <Button
                variant="accent"
                disabled={!cart || cart.items.length === 0}
                onClick={() => go('/checkout')}
              >
                Finalizar compra
              </Button>
              <Link
                to="/cart"
                onClick={closeDrawer}
                className="lift rounded-[10px] border border-ink px-6 py-[13px] text-center text-[15px]"
              >
                Ver sacola
              </Link>
            </div>
          </>
        )}
      </aside>
    </>
  )
}
