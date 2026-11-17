import { useState, type FormEvent } from 'react'
import { api, errorMessage } from '../api/client'
import type { ShippingEstimate as Estimate } from '../api/types'
import { formatBRL, formatDays, maskCep, SHIPPING_LABEL } from '../lib/format'

export default function ShippingEstimate({ orderValue }: { orderValue: number }) {
  const [cep, setCep] = useState('')
  const [result, setResult] = useState<Estimate | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  async function lookup(event: FormEvent) {
    event.preventDefault()
    if (cep.replace(/\D/g, '').length !== 8) {
      setResult(null)
      setError('Informe um CEP com 8 dígitos.')
      return
    }

    setLoading(true)
    setError(null)
    try {
      setResult(await api<Estimate>(`/api/shipping/estimate?cep=${cep.replace(/\D/g, '')}&orderValue=${orderValue}`))
    } catch (e) {
      setResult(null)
      setError(errorMessage(e).startsWith('CEP not found') ? 'CEP não encontrado. Confira e tente novamente.' : errorMessage(e))
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="flex flex-col gap-2.5">
      <form
        onSubmit={lookup}
        className="flex items-center gap-2.5 rounded-xl border border-line bg-paper px-3.5 py-3 text-sm"
      >
        <span className="whitespace-nowrap text-muted">Calcular frete</span>
        <input
          value={cep}
          onChange={(e) => setCep(maskCep(e.target.value))}
          placeholder="00000-000"
          inputMode="numeric"
          aria-label="CEP"
          className="min-w-0 flex-1 bg-transparent text-ink outline-none"
        />
        <button type="submit" disabled={loading} className="cursor-pointer font-semibold text-forest hover:opacity-65">
          {loading ? '...' : 'OK'}
        </button>
      </form>
      {error && <div className="text-[13px] text-danger">{error}</div>}
      {result && (
        <div className="animate-fade-up flex flex-col gap-2">
          <div className="text-[13px] text-muted">
            Entrega para <strong className="text-ink">{result.place}</strong>
          </div>
          {result.options.map((option) => (
            <div key={option.method} className="flex justify-between gap-3 text-sm">
              <span>
                {SHIPPING_LABEL[option.method]} <span className="text-faint">· {formatDays(option.estimatedDays)}</span>
              </span>
              <strong className="font-semibold whitespace-nowrap">
                {option.price === 0 ? 'Grátis' : formatBRL(option.price)}
              </strong>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
