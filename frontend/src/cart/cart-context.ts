import { createContext } from 'react'
import type { Cart } from '../api/types'

export interface ActionResult {
  ok: boolean
  needsLogin?: boolean
  error?: string
}

export interface CartState {
  cart: Cart | null
  count: number
  loading: boolean
  busy: boolean
  drawerOpen: boolean
  justAdded: boolean
  openDrawer: () => void
  closeDrawer: () => void
  addItem: (productVariationId: number, quantity: number, options?: { openDrawer?: boolean }) => Promise<ActionResult>
  updateQuantity: (itemId: number, quantity: number) => Promise<ActionResult>
  removeItem: (itemId: number) => Promise<ActionResult>
  applyCoupon: (code: string) => Promise<ActionResult>
  removeCoupon: () => Promise<ActionResult>
  reload: () => void
}

export const CartContext = createContext<CartState | null>(null)
