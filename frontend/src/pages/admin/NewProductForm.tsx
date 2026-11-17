import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { api, errorMessage } from '../../api/client'
import type { Product } from '../../api/types'
import { Alert, Button, Card, Field, TextareaField } from '../../components/ui'

interface Row {
  sku: string
  size: string
  color: string
  price: string
  stock: string
}

const emptyRow = (price = ''): Row => ({ sku: '', size: '', color: '', price, stock: '0' })

export default function NewProductForm({ categories, onCreated }: { categories: string[]; onCreated: () => void }) {
  const navigate = useNavigate()
  const [name, setName] = useState('')
  const [category, setCategory] = useState('')
  const [description, setDescription] = useState('')
  const [basePrice, setBasePrice] = useState('')
  const [rows, setRows] = useState<Row[]>([emptyRow()])
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const errorBox = useRef<HTMLDivElement>(null)

  // The form is long: bring a validation or server error into view.
  useEffect(() => {
    if (error) errorBox.current?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  }, [error])

  const setRow = (index: number, patch: Partial<Row>) =>
    setRows((current) => current.map((row, i) => (i === index ? { ...row, ...patch } : row)))

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)

    const price = Number(basePrice)
    if (!(price > 0)) return setError('Informe um preço base maior que zero.')
    for (const [i, row] of rows.entries()) {
      if (!row.sku.trim()) return setError(`Variação ${i + 1}: informe o SKU.`)
      if (!(Number(row.price || basePrice) > 0)) return setError(`Variação ${i + 1}: informe um preço maior que zero.`)
      if (!Number.isInteger(Number(row.stock)) || Number(row.stock) < 0)
        return setError(`Variação ${i + 1}: o estoque inicial deve ser um número inteiro, zero ou mais.`)
    }

    setBusy(true)
    try {
      const created = await api<Product>('/api/admin/products', {
        body: {
          name: name.trim(),
          category: category.trim() || null,
          description: description.trim() || null,
          basePrice: price,
          variations: rows.map((row) => ({
            sku: row.sku.trim(),
            size: row.size.trim() || null,
            color: row.color.trim() || null,
            price: Number(row.price || basePrice),
            stockQuantity: Number(row.stock),
          })),
        },
      })
      onCreated()
      navigate(`/admin/products/${created.id}`, { state: { justCreated: true } })
    } catch (e) {
      setError(errorMessage(e))
      setBusy(false)
    }
  }

  return (
    <form onSubmit={onSubmit} className="flex max-w-[960px] flex-col gap-6">
      {error && (
        <div ref={errorBox}>
          <Alert type="error">{error}</Alert>
        </div>
      )}

      <Card className="flex flex-col gap-4">
        <h2 className="font-semibold">Dados do produto</h2>
        <Field label="Nome" value={name} onChange={(e) => setName(e.target.value)} required maxLength={255} autoFocus />
        <div className="grid gap-4 sm:grid-cols-2">
          <Field
            label="Categoria"
            value={category}
            onChange={(e) => setCategory(e.target.value)}
            list="admin-categories"
            hint="Escolha uma existente para não duplicar (ex.: “Vestuário” × “Vestuario”)."
          />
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
      </Card>

      <Card className="flex flex-col gap-4">
        <div>
          <h2 className="font-semibold">Variações e estoque inicial</h2>
          <p className="text-xs text-faint">
            Cada combinação de cor e tamanho é uma variação, com SKU próprio. As fotos entram na próxima etapa.
          </p>
        </div>
        {rows.map((row, i) => (
          <div key={i} className="grid grid-cols-2 items-end gap-3 sm:grid-cols-[1.4fr_1fr_1fr_1fr_1fr_auto]">
            <Field label="SKU" value={row.sku} onChange={(e) => setRow(i, { sku: e.target.value })} className="col-span-2 sm:col-span-1" />
            <Field label="Cor" value={row.color} onChange={(e) => setRow(i, { color: e.target.value })} />
            <Field label="Tamanho" value={row.size} onChange={(e) => setRow(i, { size: e.target.value })} />
            <Field
              label="Preço (R$)"
              type="number"
              step="0.01"
              min="0.01"
              placeholder={basePrice}
              value={row.price}
              onChange={(e) => setRow(i, { price: e.target.value })}
            />
            <Field
              label="Estoque"
              type="number"
              min="0"
              step="1"
              value={row.stock}
              onChange={(e) => setRow(i, { stock: e.target.value })}
            />
            <Button
              variant="secondary"
              size="sm"
              disabled={rows.length === 1}
              onClick={() => setRows((current) => current.filter((_, idx) => idx !== i))}
              aria-label={`Remover variação ${i + 1}`}
            >
              Remover
            </Button>
          </div>
        ))}
        <div>
          <Button variant="secondary" size="sm" onClick={() => setRows((r) => [...r, emptyRow()])}>
            + Adicionar variação
          </Button>
        </div>
      </Card>

      <div>
        <Button type="submit" disabled={busy}>
          {busy ? 'Criando…' : 'Criar produto'}
        </Button>
      </div>
    </form>
  )
}
