import { Fragment, useState, type FormEvent } from 'react'
import { api, errorMessage } from '../../api/client'
import type { Product, Variation } from '../../api/types'
import { Alert, Button, Card, Field } from '../../components/ui'
import { formatBRL } from '../../lib/format'
import StockPanel from './StockPanel'

const cell = 'px-3 py-2.5 align-middle'
const input =
  'w-full min-w-0 rounded-lg border border-edge bg-paper px-2 py-1.5 text-sm outline-none focus:border-ink'

function VariationRow({
  variation,
  onChanged,
  onError,
}: {
  variation: Variation
  onChanged: () => void
  onError: (message: string | null) => void
}) {
  const [editing, setEditing] = useState(false)
  const [stockOpen, setStockOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const [draft, setDraft] = useState({
    sku: variation.sku,
    color: variation.color ?? '',
    size: variation.size ?? '',
    price: String(variation.price),
  })

  async function run(action: () => Promise<unknown>) {
    setBusy(true)
    onError(null)
    try {
      await action()
      return true
    } catch (e) {
      onError(errorMessage(e))
      return false
    } finally {
      setBusy(false)
    }
  }

  function startEditing() {
    setDraft({
      sku: variation.sku,
      color: variation.color ?? '',
      size: variation.size ?? '',
      price: String(variation.price),
    })
    setEditing(true)
  }

  async function save() {
    const ok = await run(() =>
      api(`/api/admin/variations/${variation.id}`, {
        method: 'PUT',
        body: {
          sku: draft.sku.trim(),
          color: draft.color.trim() || null,
          size: draft.size.trim() || null,
          price: Number(draft.price),
        },
      }),
    )
    if (ok) {
      setEditing(false)
      onChanged()
    }
  }

  async function toggle() {
    const ok = await run(() =>
      api(`/api/admin/variations/${variation.id}/active`, { method: 'PATCH', body: { active: !variation.active } }),
    )
    if (ok) onChanged()
  }

  return (
    <Fragment>
      <tr className={variation.active ? '' : 'bg-sand/40 text-muted'}>
        {editing ? (
          <>
            <td className={cell}>
              <input aria-label="SKU" className={input} value={draft.sku} onChange={(e) => setDraft({ ...draft, sku: e.target.value })} />
            </td>
            <td className={cell}>
              <input aria-label="Cor" className={input} value={draft.color} onChange={(e) => setDraft({ ...draft, color: e.target.value })} />
            </td>
            <td className={cell}>
              <input aria-label="Tamanho" className={input} value={draft.size} onChange={(e) => setDraft({ ...draft, size: e.target.value })} />
            </td>
            <td className={cell}>
              <input
                aria-label="Preço"
                className={input}
                type="number"
                step="0.01"
                min="0.01"
                value={draft.price}
                onChange={(e) => setDraft({ ...draft, price: e.target.value })}
              />
            </td>
          </>
        ) : (
          <>
            <td className={`${cell} font-mono text-xs`}>{variation.sku}</td>
            <td className={cell}>{variation.color ?? '—'}</td>
            <td className={cell}>{variation.size ?? '—'}</td>
            <td className={`${cell} whitespace-nowrap`}>{formatBRL(variation.price)}</td>
          </>
        )}
        <td className={`${cell} ${variation.stockQuantity === 0 ? 'font-semibold text-danger' : ''}`}>
          {variation.stockQuantity}
        </td>
        <td className={cell}>
          <div className="flex flex-wrap justify-end gap-1.5">
            {editing ? (
              <>
                <Button size="sm" disabled={busy} onClick={save}>
                  Salvar
                </Button>
                <Button variant="secondary" size="sm" disabled={busy} onClick={() => setEditing(false)}>
                  Cancelar
                </Button>
              </>
            ) : (
              <>
                <Button variant="secondary" size="sm" onClick={() => setStockOpen((o) => !o)}>
                  {stockOpen ? 'Fechar estoque' : 'Estoque'}
                </Button>
                <Button variant="secondary" size="sm" onClick={startEditing}>
                  Editar
                </Button>
                <Button variant="secondary" size="sm" disabled={busy} onClick={toggle}>
                  {variation.active ? 'Desativar' : 'Ativar'}
                </Button>
              </>
            )}
          </div>
        </td>
      </tr>
      {stockOpen && (
        <tr>
          <td colSpan={6} className="p-0">
            <StockPanel variation={variation} onChanged={onChanged} />
          </td>
        </tr>
      )}
    </Fragment>
  )
}

function AddVariationForm({ product, onChanged }: { product: Product; onChanged: () => void }) {
  const [form, setForm] = useState({ sku: '', color: '', size: '', price: String(product.basePrice), stock: '0' })
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setBusy(true)
    try {
      await api(`/api/admin/products/${product.id}/variations`, {
        body: {
          sku: form.sku.trim(),
          color: form.color.trim() || null,
          size: form.size.trim() || null,
          price: Number(form.price),
          stockQuantity: Number(form.stock),
        },
      })
      setForm({ ...form, sku: '', size: '', stock: '0' })
      onChanged()
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3 border-t border-line pt-4">
      <h3 className="text-sm font-semibold">Nova variação</h3>
      {error && <Alert type="error">{error}</Alert>}
      <div className="grid grid-cols-2 items-end gap-3 sm:grid-cols-[1.4fr_1fr_1fr_1fr_1fr_auto]">
        <Field label="SKU" value={form.sku} onChange={(e) => setForm({ ...form, sku: e.target.value })} required className="col-span-2 sm:col-span-1" />
        <Field label="Cor" value={form.color} onChange={(e) => setForm({ ...form, color: e.target.value })} />
        <Field label="Tamanho" value={form.size} onChange={(e) => setForm({ ...form, size: e.target.value })} />
        <Field
          label="Preço (R$)"
          type="number"
          step="0.01"
          min="0.01"
          value={form.price}
          onChange={(e) => setForm({ ...form, price: e.target.value })}
          required
        />
        <Field
          label="Estoque inicial"
          type="number"
          min="0"
          step="1"
          value={form.stock}
          onChange={(e) => setForm({ ...form, stock: e.target.value })}
          required
        />
        <Button type="submit" disabled={busy}>
          Adicionar
        </Button>
      </div>
    </form>
  )
}

export default function VariationsCard({ product, onChanged }: { product: Product; onChanged: () => void }) {
  const [error, setError] = useState<string | null>(null)

  return (
    <Card className="flex flex-col gap-4">
      <div>
        <h2 className="font-semibold">Variações e estoque</h2>
        <p className="text-xs text-faint">
          O estoque só muda por movimentações (reposição, perda, correção) ou por vendas, assim o histórico fica sempre
          fechado com o saldo. Variações desativadas somem da loja, mas continuam nos pedidos antigos.
        </p>
      </div>
      {error && <Alert type="error">{error}</Alert>}
      <div className="-mx-2 overflow-x-auto">
        <table className="w-full min-w-[680px] text-left text-sm">
          <thead className="border-b border-line text-xs tracking-wide text-faint uppercase">
            <tr>
              <th className="px-3 py-2 font-medium">SKU</th>
              <th className="px-3 py-2 font-medium">Cor</th>
              <th className="px-3 py-2 font-medium">Tamanho</th>
              <th className="px-3 py-2 font-medium">Preço</th>
              <th className="px-3 py-2 font-medium">Estoque</th>
              <th className="px-3 py-2" />
            </tr>
          </thead>
          <tbody className="divide-y divide-line">
            {product.variations.map((v) => (
              <VariationRow key={v.id} variation={v} onChanged={onChanged} onError={setError} />
            ))}
          </tbody>
        </table>
      </div>
      <AddVariationForm product={product} onChanged={onChanged} />
    </Card>
  )
}
