import { useMemo, useState, type FormEvent } from 'react'
import { api, errorMessage } from '../../api/client'
import type { AdminPromotion, Product } from '../../api/types'
import { Alert, Button, Card, Field } from '../../components/ui'
import { formatBRL } from '../../lib/format'

// <input type="datetime-local"> wants "YYYY-MM-DDTHH:mm"; the API uses local date-times without a zone.
const toInput = (iso: string | null) => (iso ? iso.slice(0, 16) : '')
const toApi = (value: string) => (value ? `${value}:00` : null)

export default function PromotionForm({
  promotion,
  products,
  categories,
  onSaved,
}: {
  promotion?: AdminPromotion
  products: Product[]
  categories: string[]
  onSaved: (saved: AdminPromotion) => void
}) {
  const editing = promotion !== undefined
  const [name, setName] = useState(promotion?.name ?? '')
  const [percent, setPercent] = useState(promotion ? String(promotion.discountPercent) : '')
  const [startsAt, setStartsAt] = useState(toInput(promotion?.startsAt ?? null))
  const [endsAt, setEndsAt] = useState(toInput(promotion?.endsAt ?? null))
  const [category, setCategory] = useState(promotion?.category ?? '')
  const [chosen, setChosen] = useState<Set<number>>(new Set(promotion?.products.map((p) => p.id) ?? []))
  const [query, setQuery] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const visible = useMemo(() => {
    const term = query.trim().toLowerCase()
    return products.filter((p) => !term || p.name.toLowerCase().includes(term))
  }, [products, query])

  const pct = Number(percent)
  const example = pct > 0 && pct <= 90 ? Math.round(10000 * (1 - pct / 100)) / 100 : null

  function toggle(id: number) {
    setChosen((current) => {
      const next = new Set(current)
      if (!next.delete(id)) next.add(id)
      return next
    })
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    if (!(pct >= 1 && pct <= 90)) return setError('O desconto deve ficar entre 1% e 90%.')
    if (startsAt && endsAt && endsAt <= startsAt) return setError('O fim deve ser depois do início.')
    if (!category.trim() && chosen.size === 0) return setError('Escolha pelo menos um produto ou uma categoria.')

    const body = {
      name: name.trim(),
      discountPercent: pct,
      startsAt: toApi(startsAt),
      endsAt: toApi(endsAt),
      category: category.trim() || null,
      productIds: [...chosen],
    }
    setBusy(true)
    try {
      const saved = editing
        ? await api<AdminPromotion>(`/api/admin/promotions/${promotion.id}`, { method: 'PUT', body })
        : await api<AdminPromotion>('/api/admin/promotions', { body })
      onSaved(saved)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="flex max-w-[760px] flex-col gap-6">
      {error && <Alert type="error">{error}</Alert>}

      <Card className="flex flex-col gap-4">
        <Field
          label="Nome da promoção"
          value={name}
          onChange={(e) => setName(e.target.value)}
          maxLength={100}
          required
          autoFocus={!editing}
          hint="Aparece para o cliente no produto, na sacola e no pedido (ex.: Liquidação de Outono)."
        />
        <div className="grid gap-4 sm:grid-cols-3">
          <Field
            label="Desconto (%)"
            type="number"
            step="0.5"
            min="1"
            max="90"
            value={percent}
            onChange={(e) => setPercent(e.target.value)}
            required
            hint={example !== null ? `Exemplo: ${formatBRL(100)} vira ${formatBRL(example)}` : 'De 1% a 90%.'}
          />
          <Field
            label="Começa em"
            type="datetime-local"
            value={startsAt}
            onChange={(e) => setStartsAt(e.target.value)}
            hint="Em branco: já vale."
          />
          <Field
            label="Termina em"
            type="datetime-local"
            value={endsAt}
            onChange={(e) => setEndsAt(e.target.value)}
            hint="Em branco: sem fim. Aparece a contagem regressiva quando falta menos de uma semana."
          />
        </div>
      </Card>

      <Card className="flex flex-col gap-4">
        <div>
          <h2 className="font-semibold">Em quais produtos vale</h2>
          <p className="text-xs text-faint">
            Marque produtos, escolha uma categoria inteira, ou os dois. Se um produto estiver em mais de uma promoção, vale
            a de maior desconto (elas não se somam). O cupom é aplicado depois, sobre o preço já com desconto.
          </p>
        </div>

        <Field
          label="Categoria inteira (opcional)"
          value={category}
          onChange={(e) => setCategory(e.target.value)}
          list="promo-categories"
          maxLength={100}
        />
        <datalist id="promo-categories">
          {categories.map((c) => (
            <option key={c} value={c} />
          ))}
        </datalist>

        <div className="flex flex-col gap-2">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-[13px] text-muted">
              Produtos escolhidos: <strong className="text-ink">{chosen.size}</strong>
            </span>
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Filtrar produtos"
              aria-label="Filtrar produtos"
              className="w-56 rounded-full border border-edge bg-paper px-3.5 py-2 text-sm outline-none focus:border-ink"
            />
          </div>
          <ul className="max-h-72 divide-y divide-line overflow-y-auto rounded-xl border border-line bg-paper">
            {visible.length === 0 && <li className="px-4 py-3 text-sm text-faint">Nenhum produto encontrado.</li>}
            {visible.map((p) => (
              <li key={p.id}>
                <label className="flex cursor-pointer items-center gap-3 px-4 py-2.5 text-sm hover:bg-sand/40">
                  <input
                    type="checkbox"
                    checked={chosen.has(p.id)}
                    onChange={() => toggle(p.id)}
                    className="h-4 w-4 accent-ink"
                  />
                  <span className="min-w-0 flex-1">
                    <span className="block truncate">{p.name}</span>
                    <span className="block text-xs text-faint">{p.category || 'Sem categoria'}</span>
                  </span>
                  <span className="text-xs text-muted">{formatBRL(p.basePrice)}</span>
                </label>
              </li>
            ))}
          </ul>
        </div>
      </Card>

      <div>
        <Button type="submit" disabled={busy}>
          {busy ? 'Salvando…' : editing ? 'Salvar alterações' : 'Criar promoção'}
        </Button>
      </div>
    </form>
  )
}
