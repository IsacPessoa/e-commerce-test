import { useState, type FormEvent } from 'react'
import type { Shipment } from '../../api/types'
import { Alert, Button, Field } from '../../components/ui'

export interface TrackingValues {
  carrier: string
  trackingCode: string
  trackingUrl: string
}

const CARRIERS = ['Correios', 'Jadlog', 'Loggi', 'Total Express', 'Azul Cargo']

/** Dispatch data: asked when marking an order as shipped, and again to fix a typo while it is on its way. */
export default function TrackingForm({
  initial,
  submitLabel,
  busy,
  onSubmit,
  onCancel,
}: {
  initial?: Shipment | null
  submitLabel: string
  busy: boolean
  onSubmit: (values: TrackingValues) => void
  onCancel: () => void
}) {
  const [carrier, setCarrier] = useState(initial?.carrier ?? 'Correios')
  const [code, setCode] = useState(initial?.trackingCode ?? '')
  const [url, setUrl] = useState(initial?.trackingUrl ?? '')
  const [error, setError] = useState<string | null>(null)

  const isCorreios = carrier.trim().toLowerCase() === 'correios'

  function submit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    const normalized = code.replace(/\s+/g, '').toUpperCase()
    if (isCorreios && !/^[A-Z]{2}\d{9}[A-Z]{2}$/.test(normalized)) {
      return setError('O código dos Correios tem 2 letras, 9 números e 2 letras (ex.: AA123456789BR).')
    }
    if (url.trim() && !/^https?:\/\/\S+$/i.test(url.trim())) {
      return setError('O link de rastreio deve começar com http:// ou https://.')
    }
    onSubmit({ carrier: carrier.trim(), trackingCode: normalized, trackingUrl: url.trim() })
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3 rounded-xl border border-line bg-sand/40 p-4">
      {error && <Alert type="error">{error}</Alert>}
      <div className="grid gap-3 sm:grid-cols-2">
        <Field
          label="Transportadora"
          value={carrier}
          onChange={(e) => setCarrier(e.target.value)}
          list="carriers"
          maxLength={50}
          required
        />
        <Field
          label="Código de rastreio"
          value={code}
          onChange={(e) => setCode(e.target.value)}
          placeholder="AA123456789BR"
          maxLength={60}
          required
          autoFocus
          inputClassName="font-mono uppercase"
        />
      </div>
      <datalist id="carriers">
        {CARRIERS.map((c) => (
          <option key={c} value={c} />
        ))}
      </datalist>
      <Field
        label="Link de rastreio (opcional)"
        value={url}
        onChange={(e) => setUrl(e.target.value)}
        placeholder="https://..."
        maxLength={500}
        hint={isCorreios ? 'Em branco: usamos o link de rastreio dos Correios.' : 'Em branco: o cliente vê só o código.'}
      />
      <div className="flex gap-2">
        <Button type="submit" size="sm" disabled={busy}>
          {busy ? 'Salvando…' : submitLabel}
        </Button>
        <Button variant="secondary" size="sm" disabled={busy} onClick={onCancel}>
          Cancelar
        </Button>
      </div>
      <p className="text-xs text-faint">O cliente recebe o código por e-mail ao confirmar o envio.</p>
    </form>
  )
}
