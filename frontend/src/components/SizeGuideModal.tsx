import { useEffect } from 'react'
import type { GuideKey } from '../lib/catalog'
import { SIZE_GUIDES } from '../lib/sizeGuides'

export default function SizeGuideModal({
  guideKey,
  selectedSize,
  onClose,
}: {
  guideKey: GuideKey
  selectedSize: string | null
  onClose: () => void
}) {
  const guide = SIZE_GUIDES[guideKey]

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => event.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  return (
    <>
      <div onClick={onClose} className="animate-fade-in fixed inset-0 z-50 bg-ink/40" />
      <div className="pointer-events-none fixed inset-0 z-[51] grid place-items-center p-4">
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Guia de medidas"
          className="animate-fade-up pointer-events-auto max-h-[calc(100vh-32px)] w-[min(720px,100%)] overflow-auto rounded-[20px] bg-cream shadow-[0_24px_60px_rgba(34,48,42,.25)]"
        >
          <div className="flex items-start justify-between gap-4 px-7 pt-7">
            <div>
              <div className="mb-1.5 text-xs font-semibold tracking-[0.1em] text-terra uppercase">{guide.kicker}</div>
              <div className="font-serif text-[40px] leading-none">Guia de medidas</div>
              <p className="mt-2 text-sm text-muted">{guide.sub}</p>
            </div>
            <button
              onClick={onClose}
              aria-label="Fechar"
              className="h-10 w-10 flex-none cursor-pointer rounded-full text-2xl hover:bg-sand-2"
            >
              ×
            </button>
          </div>

          <div className="overflow-x-auto px-7 pt-5">
            <div
              className="grid min-w-[420px] overflow-hidden rounded-xl border border-line bg-paper text-sm"
              style={{ gridTemplateColumns: `repeat(${guide.head.length}, minmax(0, 1fr))` }}
            >
              {guide.head.map((cell) => (
                <div key={cell} className="bg-ink px-3.5 py-3 text-[13px] font-medium text-cream">
                  {cell}
                </div>
              ))}
              {guide.rows.map((row, rowIndex) =>
                row.map((cell, cellIndex) => {
                  const selected = !!selectedSize && row[0] === selectedSize
                  return (
                    <div
                      key={`${rowIndex}-${cellIndex}`}
                      className={`border-t border-line px-3.5 py-3 tabular-nums ${
                        selected ? 'bg-[#fbeee7] font-semibold text-[#a4512d]' : rowIndex % 2 ? 'bg-[#f9f6f1]' : 'bg-paper'
                      } ${cellIndex === 0 ? 'font-semibold' : ''}`}
                    >
                      {cell}
                    </div>
                  )
                }),
              )}
            </div>
            <div className="mt-2 text-xs text-faint">Medidas do corpo em centímetros. {guide.note}</div>
          </div>

          <div className="grid grid-cols-[repeat(auto-fit,minmax(180px,1fr))] gap-4 px-7 pt-6 pb-7">
            {guide.tips.map((tip, index) => (
              <div key={tip.title} className="flex flex-col gap-1.5">
                <div className="flex items-center gap-2.5 text-sm font-semibold">
                  <span className="grid h-6 w-6 flex-none place-items-center rounded-full bg-sand text-xs">{index + 1}</span>
                  {tip.title}
                </div>
                <div className="text-[13px] leading-[1.55] text-muted">{tip.body}</div>
              </div>
            ))}
          </div>

          <div className="mx-7 mb-7 rounded-xl bg-sand px-[18px] py-3.5 text-[13px] leading-normal">
            Entre dois tamanhos? Para caimento mais justo escolha o menor; para mais conforto, o maior.
          </div>
        </div>
      </div>
    </>
  )
}
