import type { Dashboard } from '../api/types'
import { formatBRL, formatDayMonth } from '../lib/format'

const W = 640
const H = 190
const PAD = { top: 12, right: 8, bottom: 26, left: 8 }

/** A "nice" ceiling for the axis (1, 2, 2.5, 5 x 10^n), so the tallest bar does not touch the top. */
function niceMax(value: number) {
  if (value <= 0) return 1
  const exp = Math.pow(10, Math.floor(Math.log10(value)))
  const f = value / exp
  return (f <= 1 ? 1 : f <= 2 ? 2 : f <= 2.5 ? 2.5 : f <= 5 ? 5 : 10) * exp
}

/** Revenue per day as bars. Plain SVG: no chart library for a single chart. */
export default function SalesChart({ daily }: { daily: Dashboard['daily'] }) {
  const max = niceMax(Math.max(...daily.map((d) => d.revenue), 0))
  const innerW = W - PAD.left - PAD.right
  const innerH = H - PAD.top - PAD.bottom
  const slot = innerW / daily.length
  const barW = Math.max(2, slot * 0.68)
  const total = daily.reduce((sum, d) => sum + d.revenue, 0)
  const labelEvery = Math.ceil(daily.length / 6)

  return (
    <svg
      viewBox={`0 0 ${W} ${H}`}
      role="img"
      aria-label={`Vendas por dia, de ${formatDayMonth(daily[0].date)} a ${formatDayMonth(daily[daily.length - 1].date)}: ${formatBRL(total)} no total`}
      className="h-auto w-full"
    >
      {[0, 0.5, 1].map((t) => {
        const y = PAD.top + innerH * (1 - t)
        return (
          <g key={t}>
            <line x1={PAD.left} x2={W - PAD.right} y1={y} y2={y} className="stroke-line" strokeDasharray={t === 0 ? undefined : '3 4'} />
            {t > 0 && (
              <text x={PAD.left} y={y - 3} className="fill-faint text-[10px]">
                {formatBRL(max * t)}
              </text>
            )}
          </g>
        )
      })}

      {daily.map((d, i) => {
        const h = d.revenue > 0 ? Math.max(2, (d.revenue / max) * innerH) : 0
        const x = PAD.left + i * slot + (slot - barW) / 2
        const isToday = i === daily.length - 1
        return (
          <g key={d.date}>
            {/* Invisible full-height hit area so thin bars are easy to hover. */}
            <rect x={PAD.left + i * slot} y={PAD.top} width={slot} height={innerH} fill="transparent">
              <title>{`${formatDayMonth(d.date)}: ${formatBRL(d.revenue)} · ${d.orders} ${d.orders === 1 ? 'pedido' : 'pedidos'}`}</title>
            </rect>
            {h > 0 && (
              <rect
                x={x}
                y={PAD.top + innerH - h}
                width={barW}
                height={h}
                rx={Math.min(3, barW / 2)}
                className={isToday ? 'fill-terra' : 'fill-forest'}
                pointerEvents="none"
              />
            )}
            {(i % labelEvery === 0 || isToday) && (
              <text
                x={PAD.left + i * slot + slot / 2}
                y={H - 8}
                textAnchor="middle"
                className="fill-faint text-[10px]"
              >
                {formatDayMonth(d.date)}
              </text>
            )}
          </g>
        )
      })}
    </svg>
  )
}
