import type { OrderStatus, ShippingMethod } from '../api/types'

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
  PAID: 'Pago',
  PROCESSING: 'Em separação',
  SHIPPED: 'Enviado',
  DELIVERED: 'Entregue',
  CANCELED: 'Cancelado',
}

export const FREE_SHIPPING_FROM = 300
