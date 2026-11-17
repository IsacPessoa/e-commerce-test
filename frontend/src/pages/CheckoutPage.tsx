import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import type { Address, Cart, CepInfo, CheckoutSummary, Order, ShippingMethod, ShippingQuote } from '../api/types'
import { Alert, Button, Card, Field, Loading, PageTitle } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import { formatBRL, formatCep, variationLabel } from '../lib/format'

const EMPTY_ADDRESS = {
  label: '',
  recipient: '',
  cep: '',
  street: '',
  number: '',
  complement: '',
  neighborhood: '',
  city: '',
  state: '',
}

function NewAddressForm({ onSaved, onCancel }: { onSaved: (address: Address) => void; onCancel: () => void }) {
  const [form, setForm] = useState(EMPTY_ADDRESS)
  const [error, setError] = useState<string | null>(null)
  const [lookupMessage, setLookupMessage] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const set = (field: keyof typeof EMPTY_ADDRESS) => (e: { target: { value: string } }) =>
    setForm((current) => ({ ...current, [field]: e.target.value }))

  async function lookupCep() {
    const digits = form.cep.replace(/\D/g, '')
    if (digits.length !== 8) return
    setLookupMessage('Looking up CEP...')
    try {
      const info = await api<CepInfo>(`/api/cep/${digits}`)
      setForm((current) => ({
        ...current,
        street: info.street || current.street,
        neighborhood: info.neighborhood || current.neighborhood,
        city: info.city,
        state: info.state,
      }))
      setLookupMessage(null)
    } catch (e) {
      setLookupMessage(errorMessage(e))
    }
  }

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const saved = await api<Address>('/api/addresses', {
        body: { ...form, label: form.label || null, complement: form.complement || null },
      })
      onSaved(saved)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={onSubmit} className="mt-4 space-y-3 rounded-lg border border-slate-200 bg-slate-50 p-4">
      {error && <Alert type="error">{error}</Alert>}
      <div className="grid gap-3 sm:grid-cols-2">
        <Field label="Recipient" value={form.recipient} onChange={set('recipient')} required />
        <Field label="Label (optional)" value={form.label} onChange={set('label')} placeholder="Home" />
        <Field
          label="CEP"
          value={form.cep}
          onChange={set('cep')}
          onBlur={lookupCep}
          placeholder="01310-100"
          hint={lookupMessage ?? 'Leave the field to auto-fill the address'}
          required
        />
        <Field label="Street" value={form.street} onChange={set('street')} required />
        <Field label="Number" value={form.number} onChange={set('number')} required />
        <Field label="Complement" value={form.complement} onChange={set('complement')} />
        <Field label="Neighborhood" value={form.neighborhood} onChange={set('neighborhood')} required />
        <Field label="City" value={form.city} onChange={set('city')} required />
        <Field label="State (UF)" value={form.state} onChange={set('state')} maxLength={2} required />
      </div>
      <div className="flex gap-2">
        <Button type="submit" disabled={busy}>
          {busy ? 'Saving...' : 'Save address'}
        </Button>
        <Button type="button" variant="secondary" onClick={onCancel}>
          Cancel
        </Button>
      </div>
    </form>
  )
}

function PaymentForm({
  disabled,
  onPay,
}: {
  disabled: boolean
  onPay: (payment: { cardHolder: string; cardNumber: string; expiry: string; cvv: string }) => Promise<void>
}) {
  const [card, setCard] = useState({
    cardHolder: 'Test User',
    cardNumber: '4242 4242 4242 4242',
    expiry: '12/30',
    cvv: '123',
  })
  const [busy, setBusy] = useState(false)

  const set = (field: keyof typeof card) => (e: { target: { value: string } }) =>
    setCard((current) => ({ ...current, [field]: e.target.value }))

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    try {
      await onPay(card)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={onSubmit} className="space-y-3">
      <div className="grid gap-3 sm:grid-cols-2">
        <Field label="Name on card" value={card.cardHolder} onChange={set('cardHolder')} required className="sm:col-span-2" />
        <Field label="Card number" value={card.cardNumber} onChange={set('cardNumber')} required className="sm:col-span-2" />
        <Field label="Expiry (MM/YY)" value={card.expiry} onChange={set('expiry')} required />
        <Field label="CVV" value={card.cvv} onChange={set('cvv')} required />
      </div>
      <details className="text-xs text-slate-500">
        <summary className="cursor-pointer">Test cards</summary>
        <ul className="mt-1 list-disc pl-5">
          <li>4242 4242 4242 4242: approved (Visa)</li>
          <li>5555 5555 5555 4444: approved (Mastercard)</li>
          <li>4000 0000 0000 0002: declined</li>
          <li>4000 0000 0000 9995: insufficient funds</li>
        </ul>
      </details>
      <Button type="submit" disabled={disabled || busy} className="w-full">
        {busy ? 'Processing payment...' : 'Pay and place order'}
      </Button>
    </form>
  )
}

export default function CheckoutPage() {
  const navigate = useNavigate()
  const cart = useFetch<Cart>('/api/cart')
  const addresses = useFetch<Address[]>('/api/addresses')

  const [chosenAddressId, setChosenAddressId] = useState<number | null>(null)
  const [chosenMethod, setChosenMethod] = useState<ShippingMethod | null>(null)
  const [showForm, setShowForm] = useState(false)
  const [orderError, setOrderError] = useState<string | null>(null)

  const addressId = chosenAddressId ?? addresses.data?.[0]?.id ?? null

  const quote = useFetch<ShippingQuote>(addressId ? `/api/shipping/options?addressId=${addressId}` : null)
  const options = quote.data?.options
  const method = options?.some((o) => o.method === chosenMethod) ? chosenMethod : (options?.[0]?.method ?? null)

  const summary = useFetch<CheckoutSummary>(
    addressId && method ? `/api/checkout/summary?addressId=${addressId}&shippingMethod=${method}` : null,
  )

  async function placeOrder(payment: { cardHolder: string; cardNumber: string; expiry: string; cvv: string }) {
    setOrderError(null)
    try {
      const order = await api<Order>('/api/orders', { body: { addressId, shippingMethod: method, payment } })
      navigate(`/orders/${order.id}`)
    } catch (e) {
      setOrderError(errorMessage(e))
      summary.reload()
    }
  }

  if ((cart.loading && !cart.data) || (addresses.loading && !addresses.data)) return <Loading />

  if (cart.data && cart.data.items.length === 0) {
    return (
      <>
        <PageTitle>Checkout</PageTitle>
        <Card className="text-center">
          <p className="mb-4 text-slate-600">Your cart is empty.</p>
          <Link to="/" className="text-indigo-600 hover:underline">
            Browse the catalog
          </Link>
        </Card>
      </>
    )
  }

  return (
    <>
      <PageTitle>Checkout</PageTitle>
      <div className="grid gap-6 lg:grid-cols-[1fr_340px]">
        <div className="space-y-6">
          <Card>
            <h2 className="mb-3 font-semibold text-slate-900">1. Delivery address</h2>
            {addresses.error && <Alert type="error">{addresses.error}</Alert>}
            {addresses.data?.length === 0 && !showForm && <p className="text-sm text-slate-600">No saved addresses yet.</p>}
            <div className="space-y-2">
              {addresses.data?.map((a) => (
                <label
                  key={a.id}
                  className={`flex cursor-pointer items-start gap-3 rounded-lg border p-3 text-sm ${
                    a.id === addressId ? 'border-indigo-500 bg-indigo-50' : 'border-slate-200'
                  }`}
                >
                  <input type="radio" name="address" checked={a.id === addressId} onChange={() => setChosenAddressId(a.id)} />
                  <span>
                    <strong>{a.label || a.recipient}</strong>
                    <br />
                    {a.street}, {a.number}
                    {a.complement ? ` - ${a.complement}` : ''} - {a.neighborhood}
                    <br />
                    {a.city}/{a.state} · CEP {formatCep(a.cep)}
                  </span>
                </label>
              ))}
            </div>
            {showForm ? (
              <NewAddressForm
                onCancel={() => setShowForm(false)}
                onSaved={(address) => {
                  setShowForm(false)
                  setChosenAddressId(address.id)
                  addresses.reload()
                }}
              />
            ) : (
              <Button variant="secondary" className="mt-3" onClick={() => setShowForm(true)}>
                + New address
              </Button>
            )}
          </Card>

          <Card>
            <h2 className="mb-3 font-semibold text-slate-900">2. Shipping</h2>
            {!addressId && <p className="text-sm text-slate-600">Choose an address first.</p>}
            {quote.loading && <Loading text="Calculating shipping..." />}
            {quote.error && <Alert type="error">{quote.error}</Alert>}
            <div className="space-y-2">
              {options?.map((o) => (
                <label
                  key={o.method}
                  className={`flex cursor-pointer items-center gap-3 rounded-lg border p-3 text-sm ${
                    o.method === method ? 'border-indigo-500 bg-indigo-50' : 'border-slate-200'
                  }`}
                >
                  <input type="radio" name="shipping" checked={o.method === method} onChange={() => setChosenMethod(o.method)} />
                  <span className="flex-1">
                    <strong>{o.method === 'ECONOMICO' ? 'Economy' : 'Express'}</strong> · {o.estimatedDays} day(s)
                  </span>
                  <span className="font-medium">{o.free ? 'Free' : formatBRL(o.price)}</span>
                </label>
              ))}
            </div>
            {quote.data && (
              <p className="mt-2 text-xs text-slate-500">
                Free economy shipping from {formatBRL(quote.data.freeShippingThreshold)} (after discounts).
              </p>
            )}
          </Card>

          <Card>
            <h2 className="mb-3 font-semibold text-slate-900">3. Payment</h2>
            {orderError && (
              <div className="mb-3">
                <Alert type="error">{orderError}</Alert>
              </div>
            )}
            <PaymentForm disabled={!summary.data || summary.loading || !!summary.error} onPay={placeOrder} />
          </Card>
        </div>

        <Card className="h-fit">
          <h2 className="mb-3 font-semibold text-slate-900">Order summary</h2>
          {summary.loading && <Loading />}
          {summary.error && <Alert type="error">{summary.error}</Alert>}
          {summary.data && (
            <>
              <ul className="mb-3 space-y-1 border-b border-slate-100 pb-3 text-sm">
                {summary.data.items.map((i) => (
                  <li key={i.id} className="flex justify-between gap-2">
                    <span>
                      {i.quantity}x {i.productName} ({variationLabel(i.size, i.color)})
                    </span>
                    <span>{formatBRL(i.subtotal)}</span>
                  </li>
                ))}
              </ul>
              <dl className="space-y-1 text-sm">
                <div className="flex justify-between">
                  <dt>Subtotal</dt>
                  <dd>{formatBRL(summary.data.subtotal)}</dd>
                </div>
                <div className="flex justify-between text-green-700">
                  <dt>Discount{summary.data.couponCode ? ` (${summary.data.couponCode})` : ''}</dt>
                  <dd>- {formatBRL(summary.data.discount)}</dd>
                </div>
                <div className="flex justify-between">
                  <dt>Shipping</dt>
                  <dd>{summary.data.shippingPrice === 0 ? 'Free' : formatBRL(summary.data.shippingPrice)}</dd>
                </div>
                <div className="flex justify-between border-t border-slate-100 pt-2 text-base font-semibold">
                  <dt>Total</dt>
                  <dd>{formatBRL(summary.data.total)}</dd>
                </div>
              </dl>
            </>
          )}
        </Card>
      </div>
    </>
  )
}
