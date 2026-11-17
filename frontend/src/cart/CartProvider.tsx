import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import type { Cart } from '../api/types'
import { useAuth } from '../auth/useAuth'
import { useFetch } from '../hooks/useFetch'
import { CartContext, type ActionResult } from './cart-context'

const PENDING_KEY = 'atelie.pending-add'

export default function CartProvider({ children }: { children: ReactNode }) {
  const { token } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const { data, loading, reload } = useFetch<Cart>(token ? '/api/cart' : null)
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [justAdded, setJustAdded] = useState(false)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    window.addEventListener('cart:changed', reload)
    return () => window.removeEventListener('cart:changed', reload)
  }, [reload])

  useEffect(() => {
    if (!token) return
    const raw = sessionStorage.getItem(PENDING_KEY)
    if (!raw) return
    sessionStorage.removeItem(PENDING_KEY)

    const { productVariationId, quantity } = JSON.parse(raw) as { productVariationId: number; quantity: number }
    api('/api/cart/items', { body: { productVariationId, quantity } })
      .then(() => {
        setJustAdded(true)
        setDrawerOpen(true)
      })
      .catch(() => undefined)
  }, [token])

  const run = useCallback(async (action: () => Promise<unknown>): Promise<ActionResult> => {
    setBusy(true)
    try {
      await action()
      return { ok: true }
    } catch (error) {
      return { ok: false, error: errorMessage(error) }
    } finally {
      setBusy(false)
    }
  }, [])

  const addItem = useCallback<
    (id: number, quantity: number, options?: { openDrawer?: boolean }) => Promise<ActionResult>
  >(
    async (productVariationId, quantity, options) => {
      if (!token) {
        sessionStorage.setItem(PENDING_KEY, JSON.stringify({ productVariationId, quantity }))
        navigate(`/login?next=${encodeURIComponent(location.pathname)}`)
        return { ok: false, needsLogin: true }
      }

      const result = await run(() => api('/api/cart/items', { body: { productVariationId, quantity } }))
      if (result.ok && options?.openDrawer !== false) {
        setJustAdded(true)
        setDrawerOpen(true)
      }
      return result
    },
    [token, navigate, location.pathname, run],
  )

  const value = useMemo(
    () => ({
      cart: token ? (data ?? null) : null,
      count: token ? (data?.items.reduce((sum, item) => sum + item.quantity, 0) ?? 0) : 0,
      loading: !!token && loading && !data,
      busy,
      drawerOpen,
      justAdded,
      openDrawer: () => {
        setJustAdded(false)
        setDrawerOpen(true)
      },
      closeDrawer: () => setDrawerOpen(false),
      addItem,
      updateQuantity: (itemId: number, quantity: number) =>
        run(() => api(`/api/cart/items/${itemId}`, { method: 'PATCH', body: { quantity } })),
      removeItem: (itemId: number) => run(() => api(`/api/cart/items/${itemId}`, { method: 'DELETE' })),
      applyCoupon: (code: string) => run(() => api('/api/cart/coupon', { body: { code } })),
      removeCoupon: () => run(() => api('/api/cart/coupon', { method: 'DELETE' })),
      reload,
    }),
    [token, data, loading, busy, drawerOpen, justAdded, addItem, run, reload],
  )

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}
