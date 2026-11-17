import { useState, type FormEvent } from 'react'
import { api, errorMessage } from '../../api/client'
import type { Product } from '../../api/types'
import { Alert, Button, Card, Field, TextareaField } from '../../components/ui'

export default function ProductDetailsCard({
  product,
  categories,
  onChanged,
}: {
  product: Product
  categories: string[]
  onChanged: () => void
}) {
  const [name, setName] = useState(product.name)
  const [category, setCategory] = useState(product.category ?? '')
  const [description, setDescription] = useState(product.description ?? '')
  const [basePrice, setBasePrice] = useState(String(product.basePrice))
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)

  async function save(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setMessage(null)
    try {
      await api(`/api/admin/products/${product.id}`, {
        method: 'PUT',
        body: {
          name: name.trim(),
          category: category.trim() || null,
          description: description.trim() || null,
          basePrice: Number(basePrice),
        },
      })
      setMessage({ type: 'success', text: 'Produto salvo.' })
      onChanged()
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  async function toggleActive() {
    setBusy(true)
    setMessage(null)
    try {
      await api(`/api/admin/products/${product.id}/active`, { method: 'PATCH', body: { active: !product.active } })
      onChanged()
    } catch (e) {
      setMessage({ type: 'error', text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  return (
    <Card>
      <form onSubmit={save} className="flex flex-col gap-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="font-semibold">Dados do produto</h2>
          <div className="flex items-center gap-3">
            <span
              className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                product.active ? 'bg-mint text-forest' : 'bg-sand text-muted'
              }`}
            >
              {product.active ? 'Ativo na loja' : 'Inativo (oculto da loja)'}
            </span>
            <Button variant="secondary" size="sm" disabled={busy} onClick={toggleActive}>
              {product.active ? 'Desativar' : 'Ativar'}
            </Button>
          </div>
        </div>
        {message && <Alert type={message.type}>{message.text}</Alert>}
        <Field label="Nome" value={name} onChange={(e) => setName(e.target.value)} required maxLength={255} />
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Categoria" value={category} onChange={(e) => setCategory(e.target.value)} list="admin-categories" />
          <Field
            label="Preço base (R$)"
            type="number"
            step="0.01"
            min="0.01"
            value={basePrice}
            onChange={(e) => setBasePrice(e.target.value)}
            required
          />
        </div>
        <datalist id="admin-categories">
          {categories.map((c) => (
            <option key={c} value={c} />
          ))}
        </datalist>
        <TextareaField label="Descrição" rows={4} value={description} onChange={(e) => setDescription(e.target.value)} />
        <div>
          <Button type="submit" disabled={busy}>
            {busy ? 'Salvando…' : 'Salvar alterações'}
          </Button>
        </div>
      </form>
    </Card>
  )
}
