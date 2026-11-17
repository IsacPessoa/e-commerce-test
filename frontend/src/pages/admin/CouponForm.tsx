import { useState, type FormEvent } from 'react'
import { api, errorMessage } from '../../api/client'
import type { Coupon, DiscountType } from '../../api/types'
import { Alert, Button, Card, Field, SelectField } from '../../components/ui'

// <input type="datetime-local"> wants "YYYY-MM-DDTHH:mm"; the API sends/accepts local date-times without a zone.
const toInput = (iso: string | null) => (iso ? iso.slice(0, 16) : '')
const toApi = (value: string) => (value ? `${value}:00` : null)

export default function CouponForm({ coupon, onSaved }: { coupon?: Coupon; onSaved: (saved: Coupon) => void }) {
  const editing = coupon !== undefined
  const [code, setCode] = useState(coupon?.code ?? '')
  const [type, setType] = useState<DiscountType>(coupon?.discountType ?? 'PERCENTAGE')
  const [value, setValue] = useState(coupon ? String(coupon.discountValue) : '')
  const [minOrder, setMinOrder] = useState(coupon && coupon.minOrderValue > 0 ? String(coupon.minOrderValue) : '')
  const [startsAt, setStartsAt] = useState(toInput(coupon?.startsAt ?? null))
  const [expiresAt, setExpiresAt] = useState(toInput(coupon?.expiresAt ?? null))
  const [maxUses, setMaxUses] = useState(coupon?.maxUses != null ? String(coupon.maxUses) : '')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError(null)

    const amount = Number(value)
    if (!(amount > 0)) return setError('Informe um valor de desconto maior que zero.')
    if (type === 'PERCENTAGE' && amount > 100) return setError('O desconto em porcentagem não pode passar de 100%.')
    if (startsAt && expiresAt && expiresAt <= startsAt) return setError('O fim da validade deve ser depois do início.')
    if (maxUses && (!Number.isInteger(Number(maxUses)) || Number(maxUses) < 0))
      return setError('O limite de usos deve ser um número inteiro, zero ou mais.')

    const body = {
      discountType: type,
      discountValue: amount,
      minOrderValue: minOrder ? Number(minOrder) : 0,
      startsAt: toApi(startsAt),
      expiresAt: toApi(expiresAt),
      maxUses: maxUses ? Number(maxUses) : null,
    }

    setBusy(true)
    try {
      const saved = editing
        ? await api<Coupon>(`/api/admin/coupons/${coupon.id}`, { method: 'PUT', body })
        : await api<Coupon>('/api/admin/coupons', { body: { ...body, code: code.trim() } })
      onSaved(saved)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="flex max-w-[720px] flex-col gap-6">
      <Card className="flex flex-col gap-4">
        {error && <Alert type="error">{error}</Alert>}

        <Field
          label="Código"
          value={code}
          onChange={(e) => setCode(e.target.value.toUpperCase())}
          required
          disabled={editing}
          maxLength={50}
          pattern="\s*[A-Za-z0-9_\-]{3,50}\s*"
          title="3 a 50 caracteres: letras, números, hífen ou sublinhado"
          autoFocus={!editing}
          inputClassName="font-mono"
          hint={
            editing
              ? 'O código não pode ser alterado: os pedidos guardam o código usado. Para trocar, crie outro cupom.'
              : 'O cliente digita este código no carrinho (maiúsculas e minúsculas valem igual).'
          }
        />

        <div className="grid gap-4 sm:grid-cols-2">
          <SelectField label="Tipo de desconto" value={type} onChange={(e) => setType(e.target.value as DiscountType)}>
            <option value="PERCENTAGE">Porcentagem (%)</option>
            <option value="FIXED">Valor fixo (R$)</option>
          </SelectField>
          <Field
            label={type === 'PERCENTAGE' ? 'Desconto (%)' : 'Desconto (R$)'}
            type="number"
            step="0.01"
            min="0.01"
            max={type === 'PERCENTAGE' ? 100 : undefined}
            value={value}
            onChange={(e) => setValue(e.target.value)}
            required
            hint={type === 'FIXED' ? 'Nunca passa do valor dos produtos no carrinho.' : undefined}
          />
        </div>

        <Field
          label="Pedido mínimo (R$)"
          type="number"
          step="0.01"
          min="0"
          value={minOrder}
          onChange={(e) => setMinOrder(e.target.value)}
          hint="Em branco: sem mínimo. Vale sobre o valor dos produtos, antes do desconto e do frete."
        />

        <div className="grid gap-4 sm:grid-cols-2">
          <Field
            label="Válido a partir de"
            type="datetime-local"
            value={startsAt}
            onChange={(e) => setStartsAt(e.target.value)}
            hint="Em branco: já vale."
          />
          <Field
            label="Válido até"
            type="datetime-local"
            value={expiresAt}
            onChange={(e) => setExpiresAt(e.target.value)}
            hint="Em branco: sem prazo. Horário do servidor."
          />
        </div>

        <Field
          label="Limite de usos"
          type="number"
          step="1"
          min="0"
          value={maxUses}
          onChange={(e) => setMaxUses(e.target.value)}
          hint={
            editing
              ? `Já usado ${coupon.usedCount} ${coupon.usedCount === 1 ? 'vez' : 'vezes'}. Em branco: ilimitado.`
              : 'Em branco: ilimitado. Cada pedido conta um uso; cancelar devolve.'
          }
        />
      </Card>

      <div>
        <Button type="submit" disabled={busy}>
          {busy ? 'Salvando…' : editing ? 'Salvar alterações' : 'Criar cupom'}
        </Button>
      </div>
    </form>
  )
}
