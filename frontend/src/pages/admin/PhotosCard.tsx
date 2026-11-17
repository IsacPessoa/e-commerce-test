import { useRef, useState, type ChangeEvent } from 'react'
import { api, errorMessage } from '../../api/client'
import type { Product } from '../../api/types'
import { Alert, Button, Card, Field } from '../../components/ui'

const MAX_PHOTOS = 8
const MAX_BYTES = 5 * 1024 * 1024
const ACCEPTED = ['image/jpeg', 'image/png', 'image/webp']

export default function PhotosCard({ product, onChanged }: { product: Product; onChanged: () => void }) {
  const input = useRef<HTMLInputElement>(null)
  const [alt, setAlt] = useState('')
  const [errors, setErrors] = useState<string[]>([])
  const [busy, setBusy] = useState(false)
  const photos = product.images
  const room = MAX_PHOTOS - photos.length

  async function upload(event: ChangeEvent<HTMLInputElement>) {
    const files = Array.from(event.target.files ?? [])
    event.target.value = '' // lets the same file be picked again
    if (files.length === 0) return

    setBusy(true)
    const problems: string[] = []
    let slots = room

    for (const file of files) {
      if (slots <= 0) {
        problems.push(`${file.name}: limite de ${MAX_PHOTOS} fotos atingido.`)
        continue
      }
      // Quick checks for a friendly message; the server validates the real content again.
      if (!ACCEPTED.includes(file.type)) {
        problems.push(`${file.name}: use JPEG, PNG ou WebP.`)
        continue
      }
      if (file.size > MAX_BYTES) {
        problems.push(`${file.name}: maior que 5 MB.`)
        continue
      }
      const form = new FormData()
      form.append('file', file)
      if (alt.trim()) form.append('alt', alt.trim())
      try {
        await api(`/api/admin/products/${product.id}/images`, { body: form })
        slots--
      } catch (e) {
        problems.push(`${file.name}: ${errorMessage(e)}`)
      }
    }

    setErrors(problems)
    setBusy(false)
    onChanged()
  }

  async function run(action: () => Promise<unknown>) {
    setBusy(true)
    setErrors([])
    try {
      await action()
      onChanged()
    } catch (e) {
      setErrors([errorMessage(e)])
    } finally {
      setBusy(false)
    }
  }

  function move(from: number, to: number) {
    const ids = photos.map((p) => p.id)
    ;[ids[from], ids[to]] = [ids[to], ids[from]]
    return run(() => api(`/api/admin/products/${product.id}/images/order`, { method: 'PUT', body: { imageIds: ids } }))
  }

  function remove(id: number) {
    if (!window.confirm('Remover esta foto? O arquivo será apagado.')) return
    return run(() => api(`/api/admin/products/${product.id}/images/${id}`, { method: 'DELETE' }))
  }

  return (
    <Card className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="font-semibold">
            Fotos <span className="font-normal text-faint">({photos.length}/{MAX_PHOTOS})</span>
          </h2>
          <p className="text-xs text-faint">
            JPEG, PNG ou WebP, até 5 MB cada. A primeira é a foto principal (cards, sacola e pedidos).
          </p>
        </div>
        <div className="flex items-end gap-3">
          <Field
            label="Texto alternativo (opcional)"
            value={alt}
            onChange={(e) => setAlt(e.target.value)}
            maxLength={255}
            placeholder="Ex.: Camisa de linho, frente"
            className="w-64"
          />
          <input
            ref={input}
            type="file"
            multiple
            accept="image/jpeg,image/png,image/webp"
            onChange={upload}
            className="hidden"
            aria-label="Escolher fotos"
          />
          <Button disabled={busy || room <= 0} onClick={() => input.current?.click()}>
            {busy ? 'Enviando…' : 'Enviar fotos'}
          </Button>
        </div>
      </div>

      {errors.length > 0 && (
        <Alert type="error">
          {errors.map((e) => (
            <div key={e}>{e}</div>
          ))}
        </Alert>
      )}

      {photos.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-edge px-6 py-10 text-center text-sm text-muted">
          Este produto ainda não tem fotos. Na loja aparece um espaço reservado com a inicial do nome.
        </div>
      ) : (
        <ul className="grid grid-cols-[repeat(auto-fill,minmax(150px,1fr))] gap-4">
          {photos.map((photo, i) => (
            <li key={photo.id} className="flex flex-col gap-2">
              <div className="relative aspect-[4/5] overflow-hidden rounded-xl bg-sand-2">
                <img src={photo.url} alt={photo.alt ?? product.name} className="h-full w-full object-cover" />
                {i === 0 && (
                  <span className="absolute top-2 left-2 rounded-full bg-cream px-2.5 py-1 text-xs font-semibold">
                    Principal
                  </span>
                )}
              </div>
              {photo.alt && <p className="truncate text-xs text-faint" title={photo.alt}>{photo.alt}</p>}
              <div className="flex gap-1.5">
                <Button
                  variant="secondary"
                  size="sm" className="flex-1"
                  disabled={busy || i === 0}
                  onClick={() => move(i, i - 1)}
                  aria-label={`Mover foto ${i + 1} para a esquerda`}
                >
                  ←
                </Button>
                <Button
                  variant="secondary"
                  size="sm" className="flex-1"
                  disabled={busy || i === photos.length - 1}
                  onClick={() => move(i, i + 1)}
                  aria-label={`Mover foto ${i + 1} para a direita`}
                >
                  →
                </Button>
                <Button
                  variant="danger"
                  size="sm" className="flex-1"
                  disabled={busy}
                  onClick={() => remove(photo.id)}
                  aria-label={`Remover foto ${i + 1}`}
                >
                  ✕
                </Button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}
