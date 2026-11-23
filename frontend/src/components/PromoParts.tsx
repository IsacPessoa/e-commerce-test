import { useEffect, useRef } from 'react'
import { useNow } from '../hooks/useNow'
import { formatBRL } from '../lib/format'

const WEEK_MS = 7 * 24 * 60 * 60 * 1000
const pad = (n: number) => String(n).padStart(2, '0')

/** "-20%" (or "-12,5%"). */
export function DiscountBadge({ percent, className = '' }: { percent: number; className?: string }) {
  return (
    <span
      className={`rounded-full bg-terra px-2.5 py-1 text-xs font-semibold whitespace-nowrap text-white ${className}`}
    >
      −{percent.toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%
    </span>
  )
}

/** The price to pay, with the normal price struck through when it is higher. */
export function PriceTag({
  sale,
  list,
  className = '',
  saleClassName = '',
}: {
  sale: number
  list?: number
  className?: string
  saleClassName?: string
}) {
  const discounted = list !== undefined && list > sale
  return (
    <span className={`inline-flex flex-wrap items-baseline gap-x-2 ${className}`}>
      {discounted && (
        <s className="text-[0.8em] font-normal text-faint" aria-label={`preço normal ${formatBRL(list)}`}>
          {formatBRL(list)}
        </s>
      )}
      <span className={`font-semibold ${discounted ? 'text-terra' : ''} ${saleClassName}`}>{formatBRL(sale)}</span>
    </span>
  )
}

/**
 * Time left until `endsAt`. A promotion that ends in more than a week just shows the date instead of a ticking
 * clock. `onEnd` fires once when it reaches zero, so the page can refresh its prices.
 */
export function Countdown({ endsAt, onEnd }: { endsAt: string; onEnd?: () => void }) {
  const end = new Date(endsAt).getTime()
  const now = useNow()
  const left = end - now
  const live = left <= WEEK_MS

  const fired = useRef(false)
  useEffect(() => {
    if (left <= 0 && !fired.current) {
      fired.current = true
      onEnd?.()
    }
  }, [left, onEnd])

  if (left <= 0) return <span>encerrada</span>
  if (!live) {
    return <span>até {new Date(endsAt).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' })}</span>
  }

  const s = Math.floor(left / 1000)
  const d = Math.floor(s / 86400)
  const h = Math.floor((s % 86400) / 3600)
  const m = Math.floor((s % 3600) / 60)
  return (
    <span className="tabular-nums" aria-label={`termina em ${d} dias, ${h} horas e ${m} minutos`}>
      {d > 0 ? `${d}d ` : ''}
      {pad(h)}h {pad(m)}m {pad(s % 60)}s
    </span>
  )
}
