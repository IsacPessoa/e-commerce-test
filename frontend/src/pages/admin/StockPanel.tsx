import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { api, errorMessage } from '../../api/client'
import type { StockMovement, StockReason, Variation } from '../../api/types'
import { Alert, Button, Field, Loading, SelectField } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import { formatDateTime, STOCK_REASON_LABEL } from '../../lib/format'

type ManualKind = Extract<StockReason, 'RESTOCK' | 'LOSS' | 'CORRECTION'>

const KIND_HELP: Record<ManualKind, string> = {
  RESTOCK: 'Entrada de mercadoria: soma a quantidade ao estoque.',
  LOSS: 'Perda, quebra ou extravio: subtrai a quantidade do estoque.',
  CORRECTION: 'Ajuste de contagem: use número negativo para reduzir (ex.: -2).',
}

export default function StockPanel({ variation, onChanged }: { variation: Variation; onChanged: () => void }) {
  const { data, loading, error, reload } = useFetch<StockMovement[]>(
    `/api/admin/variations/${variation.id}/stock-movements`,
  )
  const [kind, setKind] = useState<ManualKind>('RESTOCK')
  const [quantity, setQuantity] = useState('')
  const [note, setNote] = useState('')
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setMessage(null)

    const amount = Number(quantity)
    if (!Number.isInteger(amount) || amount === 0 || (kind !== 'CORRECTION' && amount < 0)) {
      return setMessage({ type: 'error', text: 'Informe uma quantidade inteira diferente de zero.' })
    }
    const delta = kind === 'LOSS' ? -Math.abs(amount) : amount

    setBusy(true)
    try {
      await api(`/api/admin/variations/${variation.id}/stock-movements`, {
        body: { reason: kind, delta, note: note.trim() || null },
      })
      setQuantity('')
      setNote('')
      setMessage({ type: 'success', text: 'Movimentação registrada.' })
      reload()
      onChanged()
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="flex flex-col gap-4 bg-sand/50 p-4">
      <form onSubmit={submit} className="flex flex-col gap-3">
        <div className="text-sm">
          Estoque atual de <strong>{variation.sku}</strong>: <strong>{variation.stockQuantity}</strong> un.
        </div>
        <div className="grid items-end gap-3 sm:grid-cols-[1fr_1fr_2fr_auto]">
          <SelectField label="Tipo" value={kind} onChange={(e) => setKind(e.target.value as ManualKind)}>
            <option value="RESTOCK">Reposição (entrada)</option>
            <option value="LOSS">Perda (saída)</option>
            <option value="CORRECTION">Correção (+/−)</option>
          </SelectField>
          <Field
            label="Quantidade"
            type="number"
            step="1"
            value={quantity}
            onChange={(e) => setQuantity(e.target.value)}
            required
          />
          <Field label="Observação (opcional)" value={note} onChange={(e) => setNote(e.target.value)} maxLength={255} />
          <Button type="submit" disabled={busy}>
            Registrar
          </Button>
        </div>
        <p className="text-xs text-faint">{KIND_HELP[kind]}</p>
        {message && <Alert type={message.type}>{message.text}</Alert>}
      </form>

      <div>
        <h3 className="mb-2 text-sm font-semibold">Histórico</h3>
        {loading && !data && <Loading />}
        {error && <Alert type="error">{error}</Alert>}
        {data && data.length === 0 && <p className="text-sm text-faint">Nenhuma movimentação ainda.</p>}
        {data && data.length > 0 && (
          <div className="max-h-72 overflow-auto rounded-xl border border-line bg-paper">
            <table className="w-full min-w-[560px] text-left text-xs">
              <thead className="sticky top-0 bg-paper text-faint uppercase">
                <tr>
                  <th className="px-3 py-2 font-medium">Quando</th>
                  <th className="px-3 py-2 font-medium">Tipo</th>
                  <th className="px-3 py-2 text-right font-medium">Qtd.</th>
                  <th className="px-3 py-2 text-right font-medium">Saldo</th>
                  <th className="px-3 py-2 font-medium">Quem / observação</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {data.map((m) => (
                  <tr key={m.id}>
                    <td className="px-3 py-2 whitespace-nowrap">{formatDateTime(m.createdAt)}</td>
                    <td className="px-3 py-2">{STOCK_REASON_LABEL[m.reason]}</td>
                    <td className={`px-3 py-2 text-right font-semibold ${m.delta > 0 ? 'text-forest' : 'text-danger'}`}>
                      {m.delta > 0 ? `+${m.delta}` : m.delta}
                    </td>
                    <td className="px-3 py-2 text-right">{m.balanceAfter}</td>
                    <td className="px-3 py-2 text-muted">
                      {m.actor}
                      {m.orderId && (
                        <>
                          {' · '}
                          <Link to={`/admin/orders/${m.orderId}`} className="text-terra">
                            pedido #{m.orderId}
                          </Link>
                        </>
                      )}
                      {m.note && <span className="block text-faint">{m.note}</span>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  )
}
