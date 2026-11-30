export interface Variation {
  id: number
  sku: string
  size: string | null
  color: string | null
  price: number
  stockQuantity: number
  active: boolean
  /** Price with the running promotion; null when none applies. This is what the customer pays. */
  salePrice: number | null
}

export interface ProductPhoto {
  id: number
  url: string
  alt: string | null
}

export interface Product {
  id: number
  name: string
  description: string | null
  category: string | null
  basePrice: number
  active: boolean
  createdAt: string
  variations: Variation[]
  images: ProductPhoto[]
  /** The promotion running on this product right now. */
  promotion: { id: number; name: string; discountPercent: number; endsAt: string | null } | null
}

export interface CartItem {
  id: number
  productId: number
  productVariationId: number
  productName: string
  sku: string
  size: string | null
  color: string | null
  /** What one unit costs now, promotion included. */
  unitPrice: number
  /** The normal price; higher than unitPrice when a promotion applies. */
  listPrice: number
  promotionName: string | null
  quantity: number
  subtotal: number
  imageUrl: string | null
}

export interface Cart {
  id: number
  items: CartItem[]
  subtotal: number
  discount: number
  total: number
  couponCode: string | null
}

export interface Address {
  id: number
  label: string | null
  recipient: string
  cep: string
  street: string
  number: string
  complement: string | null
  neighborhood: string
  city: string
  state: string
}

export interface CepInfo {
  cep: string
  street: string
  neighborhood: string
  city: string
  state: string
}

export type ShippingMethod = 'ECONOMICO' | 'EXPRESSO'

export interface ShippingOption {
  method: ShippingMethod
  price: number
  estimatedDays: number
  free: boolean
}

export interface ShippingQuote {
  addressId: number
  state: string
  orderValue: number
  freeShippingThreshold: number
  options: ShippingOption[]
}

export interface ShippingEstimate {
  place: string
  state: string
  options: ShippingOption[]
}

export interface Me {
  id: number
  name: string
  email: string
  role: 'CUSTOMER' | 'ADMIN'
}

export interface CheckoutSummary {
  items: CartItem[]
  couponCode: string | null
  subtotal: number
  discount: number
  shippingMethod: ShippingMethod
  shippingPrice: number
  estimatedDays: number
  total: number
}

export type OrderStatus = 'AWAITING_PAYMENT' | 'PAID' | 'PROCESSING' | 'SHIPPED' | 'DELIVERED' | 'CANCELED'

export type PaymentMethod = 'CARD' | 'PIX'
export type PaymentStatus = 'PENDING' | 'PAID' | 'CANCELED' | 'REFUNDED'

/** What the checkout needs to draw its payment step (GET /api/payments/config). */
export interface PaymentConfig {
  provider: 'FAKE' | 'STRIPE'
  methods: PaymentMethod[]
  /** Only with Stripe; it is public by design. */
  publishableKey: string | null
  expiryMinutes: number
}

export interface OrderItem {
  productId: number | null
  productName: string
  sku: string
  size: string | null
  color: string | null
  /** What was charged per unit. */
  unitPrice: number
  /** The normal price at purchase time. */
  listPrice: number
  promotionName: string | null
  quantity: number
  subtotal: number
  imageUrl: string | null
}

export interface OrderEvent {
  status: OrderStatus
  note: string | null
  at: string
}

export interface Order {
  id: number
  /** Only present in the response that places a visitor's order: the secret of its tracking link. */
  accessToken?: string | null
  number: string
  status: OrderStatus
  createdAt: string
  items: OrderItem[]
  shippingAddress: {
    recipient: string
    cep: string
    street: string
    number: string
    complement: string | null
    neighborhood: string
    city: string
    state: string
  }
  couponCode: string | null
  subtotal: number
  discount: number
  shippingMethod: ShippingMethod
  shippingPrice: number
  shippingDays: number
  total: number
  payment: OrderPayment
  timeline: OrderEvent[]
  /** Null until the order is dispatched. */
  shipment: Shipment | null
}

export interface OrderPayment {
  transactionId: string | null
  method: PaymentMethod
  status: PaymentStatus
  cardBrand: string | null
  cardLast4: string | null
  /** The next three only come while the payment is pending. */
  pixCode: string | null
  /** What the browser needs to confirm a card with Stripe. */
  clientSecret: string | null
  expiresAt: string | null
  /** Why the last card attempt was refused. */
  failure: string | null
}

export interface Shipment {
  carrier: string
  trackingCode: string
  trackingUrl: string | null
}

export interface OrderSummary {
  id: number
  number: string
  status: OrderStatus
  createdAt: string
  total: number
  itemCount: number
}

export type StockReason = 'INITIAL' | 'RESTOCK' | 'CORRECTION' | 'LOSS' | 'SALE' | 'CANCELLATION'

export interface StockMovement {
  id: number
  variationId: number
  delta: number
  balanceAfter: number
  reason: StockReason
  note: string | null
  orderId: number | null
  actor: string
  createdAt: string
}

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface AdminOrderSummary {
  id: number
  number: string
  status: OrderStatus
  createdAt: string
  total: number
  itemCount: number
  customerName: string
  customerEmail: string
  guest: boolean
}

export interface AdminOrderDetail {
  order: Order
  customerName: string
  customerEmail: string
  guest: boolean
}

export type DiscountType = 'PERCENTAGE' | 'FIXED'
export type CouponStatus = 'ACTIVE' | 'INACTIVE' | 'SCHEDULED' | 'EXPIRED' | 'EXHAUSTED'

export interface Coupon {
  id: number
  code: string
  discountType: DiscountType
  discountValue: number
  minOrderValue: number
  startsAt: string | null
  expiresAt: string | null
  maxUses: number | null
  usedCount: number
  active: boolean
  status: CouponStatus
  createdAt: string
}

export interface Dashboard {
  days: number
  from: string
  to: string
  sales: {
    revenue: number
    orders: number
    averageTicket: number
    previousRevenue: number
    previousOrders: number
    /** Null when the previous period had no sales. */
    revenueChangePct: number | null
    ordersChangePct: number | null
  }
  today: { revenue: number; orders: number }
  pending: { toProcess: number; toShip: number; inTransit: number; stalled: number }
  newCustomers: number
  canceledOrders: number
  daily: { date: string; revenue: number; orders: number }[]
  topProducts: { productId: number; name: string; units: number; revenue: number }[]
  lowStock: {
    threshold: number
    total: number
    items: {
      variationId: number
      productId: number
      productName: string
      sku: string
      size: string | null
      color: string | null
      stock: number
    }[]
  }
  recentOrders: AdminOrderSummary[]
}

export type PromotionStatus = 'ACTIVE' | 'INACTIVE' | 'SCHEDULED' | 'ENDED'

export interface AdminPromotion {
  id: number
  name: string
  discountPercent: number
  startsAt: string | null
  endsAt: string | null
  active: boolean
  status: PromotionStatus
  category: string | null
  products: { id: number; name: string }[]
  createdAt: string
}
