import { FREE_SHIPPING_FROM, formatBRL } from '../lib/format'

export default function FreeShippingBar({ value }: { value: number }) {
  const percent = Math.min(100, Math.round((value / FREE_SHIPPING_FROM) * 100))

  return (
    <div className="flex flex-col gap-2">
      <div className="text-[13px] text-muted">
        {value >= FREE_SHIPPING_FROM
          ? 'Você ganhou frete grátis na entrega econômica!'
          : `Faltam ${formatBRL(FREE_SHIPPING_FROM - value)} para frete grátis`}
      </div>
      <div className="h-1.5 overflow-hidden rounded-full bg-sand-2">
        <div
          className="h-full rounded-full bg-forest transition-[width] duration-[600ms] ease-[cubic-bezier(.2,.7,.2,1)]"
          style={{ width: `${percent}%` }}
        />
      </div>
    </div>
  )
}
