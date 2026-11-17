import { useState } from 'react'
import type { Shipment } from '../api/types'
import { Card } from './ui'

/** Where the package is: carrier, tracking code (copyable) and the link to follow it. */
export default function TrackingCard({ shipment }: { shipment: Shipment }) {
  const [copied, setCopied] = useState(false)

  async function copy() {
    try {
      await navigator.clipboard.writeText(shipment.trackingCode)
      setCopied(true)
    } catch {
      // Clipboard can be blocked; the code is on screen to be selected by hand.
    }
  }

  return (
    <Card className="text-sm leading-relaxed">
      <h2 className="mb-2 font-semibold">Rastreamento</h2>
      <p className="text-muted">{shipment.carrier}</p>
      <div className="mt-1 flex items-center gap-2">
        <code className="rounded-lg bg-sand px-2.5 py-1.5 text-[13px] font-semibold tracking-wide">
          {shipment.trackingCode}
        </code>
        <button
          type="button"
          onClick={copy}
          className="cursor-pointer text-xs text-forest underline hover:text-terra"
        >
          {copied ? 'Copiado ✓' : 'Copiar'}
        </button>
      </div>
      {shipment.trackingUrl && (
        // The link comes from the admin: open it away from this page and without handing over the opener.
        <a
          href={shipment.trackingUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="mt-3 inline-block font-medium text-forest underline hover:text-terra"
        >
          Acompanhar na transportadora ↗
        </a>
      )}
    </Card>
  )
}
