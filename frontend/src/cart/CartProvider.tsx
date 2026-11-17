import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { ApiError, api, errorMessage } from '../api/client'
import type { Cart } from '../api/types'
import { useAuth } from '../auth/useAuth'
import { useFetch } from '../hooks/useFetch'
import { guestCart } from '../lib/guestCart'
import { CartContext, type ActionResult } from './cart-context'

export default function CartProvider({ children }: { children: ReactNode }) {
  const { token } = useAuth()

  // Just logged in with a guest cart in this browser: it is merged into the account's cart first, and the
  // cart is only read afterwards (reading and merging at once would race to create the account's cart).
  const [mergedFor, setMergedFor] = useState<string | null>(null)
  const mergeStartedFor = useRef<string | null>(null)
  const merging = !!token && !!guestCart.get() && mergedFor !== token

  // The cart exists for visitors too. The server ignores `s`; it only keeps one session's cart from being
  // shown as stale data for another (login, logout, switching accounts).
  const { data, loading, reload } = useFetch<Cart>(
    merging ? null : `/api/cart?s=${token ? token.slice(-12) : 'guest'}`,
  )
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [justAdded, setJustAdded] = useState(false)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    window.addEventListener('cart:changed', reload)
    return () => window.removeEventListener('cart:changed', reload)
  }, [reload])

  useEffect(() => {
    if (!merging || !token) return
    // React dev mode runs effects twice; one merge per login is enough.
    if (mergeStartedFor.current === token) return
    mergeStartedFor.current = token

    api('/api/cart/merge', { method: 'POST' })
      .then(() => guestCart.clear())
      .catch((error) => {
        // A client error will not fix itself on retry; a network/server error will, so keep the cart for then.
        if (error instanceof ApiError && error.status < 500) guestCart.clear()
      })
      .finally(() => setMergedFor(token))
  }, [merging, token])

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
      if (!token) guestCart.ensure()

      const result = await run(() => api('/api/cart/items', { body: { productVariationId, quantity } }))
      if (result.ok && options?.openDrawer !== false) {
        setJustAdded(true)
        setDrawerOpen(true)
      }
      return result
    },
    [token, run],
  )

  const value = useMemo(
    () => ({
      cart: data ?? null,
      count: data?.items.reduce((sum, item) => sum + item.quantity, 0) ?? 0,
      loading: (loading || merging) && !data,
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
    [data, loading, merging, busy, drawerOpen, justAdded, addItem, run, reload],
  )

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}
