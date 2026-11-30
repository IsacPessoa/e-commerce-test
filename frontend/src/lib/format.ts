import type {
  Coupon,
  CouponStatus,
  OrderStatus,
  PromotionStatus,
  ShippingMethod,
  StockReason,
} from '../api/types'

const brl = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export const formatBRL = (value: number) => brl.format(value)

export const formatDateTime = (iso: string) =>
  new Date(iso).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' })

export const formatCep = (cep: string) =>
  cep.length === 8 ? `${cep.slice(0, 5)}-${cep.slice(5)}` : cep

export const maskCep = (value: string) => {
  const digits = value.replace(/\D/g, '').slice(0, 8)
  return digits.length > 5 ? `${digits.slice(0, 5)}-${digits.slice(5)}` : digits
}

export const variationLabel = (size: string | null, color: string | null) =>
  [color, size].filter(Boolean).join(' · ') || 'Único'

export const formatDays = (days: number) => `${days} ${days === 1 ? 'dia' : 'dias'}`

export const SHIPPING_LABEL: Record<ShippingMethod, string> = {
  ECONOMICO: 'Econômica',
  EXPRESSO: 'Expressa',
}

export const STATUS_LABEL: Record<OrderStatus, string> = {
  AWAITING_PAYMENT: 'Aguardando pagamento',
  PAID: 'Pago',
  PROCESSING: 'Em separação',
  SHIPPED: 'Enviado',
  DELIVERED: 'Entregue',
  CANCELED: 'Cancelado',
}

export const FREE_SHIPPING_FROM = 300

/** Mirrors the backend state machine (OrderStatus.canTransitionTo); the backend stays the authority. */
export const NEXT_STATUSES: Record<OrderStatus, OrderStatus[]> = {
  // Only the payment provider can mark an order as paid; the admin can only give up on it.
  AWAITING_PAYMENT: ['CANCELED'],
  PAID: ['PROCESSING', 'CANCELED'],
  PROCESSING: ['SHIPPED', 'CANCELED'],
  SHIPPED: ['DELIVERED'],
  DELIVERED: [],
  CANCELED: [],
}

export const STOCK_REASON_LABEL: Record<StockReason, string> = {
  INITIAL: 'Estoque inicial',
  RESTOCK: 'Reposição',
  CORRECTION: 'Correção',
  LOSS: 'Perda',
  SALE: 'Venda',
  CANCELLATION: 'Cancelamento',
}

/** "2026-11-23" -> "23/11". Parsed as local noon so a time zone shift can never move the day. */
export const formatDayMonth = (isoDate: string) =>
  new Date(`${isoDate}T12:00:00`).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' })

export const PROMOTION_STATUS_LABEL: Record<PromotionStatus, string> = {
  ACTIVE: 'No ar',
  INACTIVE: 'Desativada',
  SCHEDULED: 'Agendada',
  ENDED: 'Encerrada',
}

export const COUPON_STATUS_LABEL: Record<CouponStatus, string> = {
  ACTIVE: 'Ativo',
  INACTIVE: 'Inativo',
  SCHEDULED: 'Agendado',
  EXPIRED: 'Expirado',
  EXHAUSTED: 'Esgotado',
}

export const formatDiscount = (coupon: Pick<Coupon, 'discountType' | 'discountValue'>) =>
  coupon.discountType === 'PERCENTAGE' ? `${coupon.discountValue}%` : formatBRL(coupon.discountValue)

export const PAYMENT_METHOD_LABEL: Record<'CARD' | 'PIX', string> = {
  CARD: 'Cartão',
  PIX: 'Pix',
}

/** "Visa com final 4242", "Pix", or what is still missing. */
export function describePayment(payment: {
  method: 'CARD' | 'PIX'
  status: 'PENDING' | 'PAID' | 'CANCELED' | 'REFUNDED'
  cardBrand: string | null
  cardLast4: string | null
}) {
  const how =
    payment.method === 'PIX'
      ? 'Pix'
      : payment.cardLast4
        ? `${payment.cardBrand ?? 'Cartão'} com final ${payment.cardLast4}`
        : 'Cartão'
  const state = { PENDING: 'aguardando pagamento', PAID: 'pago', CANCELED: 'não pago', REFUNDED: 'estornado' }[payment.status]
  return { how, state }
}
