import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import type { Address, CepInfo, CheckoutSummary, Order, ShippingMethod, ShippingQuote } from '../api/types'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'
import ProductImage from '../components/ProductImage'
import { Alert, Button, Container, EmptyState, Field, Loading } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import { formatBRL, formatCep, formatDays, maskCep, SHIPPING_LABEL, variationLabel } from '../lib/format'

const EMPTY_ADDRESS = {
  recipient: '',
  cep: '',
  street: '',
  number: '',
  complement: '',
  neighborhood: '',
  city: '',
  state: '',
}

type CepStatus = 'idle' | 'loading' | 'ok' | 'error'

function SectionTitle({ children }: { children: string }) {
  return <div className="text-base font-semibold">{children}</div>
}

function NewAddressForm({
  defaultRecipient,
  onSaved,
  onCancel,
}: {
  defaultRecipient: string
  onSaved: (address: Address) => void
  onCancel?: () => void
}) {
  const [form, setForm] = useState({ ...EMPTY_ADDRESS, recipient: defaultRecipient })
  const [cepStatus, setCepStatus] = useState<CepStatus>('idle')
  const [lookedUp, setLookedUp] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const set = (field: keyof typeof EMPTY_ADDRESS) => (e: { target: { value: string } }) =>
    setForm((current) => ({ ...current, [field]: e.target.value }))

  async function lookup(digits: string) {
    setLookedUp(digits)
    setCepStatus('loading')
    try {
      const info = await api<CepInfo>(`/api/cep/${digits}`)
      setForm((current) => ({
        ...current,
        street: info.street || current.street,
        neighborhood: info.neighborhood || current.neighborhood,
        city: info.city,
        state: info.state,
      }))
      setCepStatus('ok')
    } catch {
      setCepStatus('error')
    }
  }

  function changeCep(value: string) {
    const masked = maskCep(value)
    setForm((current) => ({ ...current, cep: masked }))
    const digits = masked.replace(/\D/g, '')
    if (digits.length < 8) setCepStatus('idle')
    if (digits.length === 8 && digits !== lookedUp) void lookup(digits)
  }

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const saved = await api<Address>('/api/addresses', {
        body: { ...form, label: null, complement: form.complement || null },
      })
      onSaved(saved)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={onSubmit} className="flex flex-col gap-3">
      {error && <Alert type="error">{error}</Alert>}
      <div className="grid grid-cols-6 gap-3">
        <Field label="Nome de quem recebe" value={form.recipient} onChange={set('recipient')} required className="col-span-6" />
        <Field
          label="CEP"
          value={form.cep}
          onChange={(e) => changeCep(e.target.value)}
          placeholder="00000-000"
          inputMode="numeric"
          required
          className="col-span-6 sm:col-span-2"
        />
        <div className="col-span-6 flex items-end gap-3.5 pb-3 text-[13px] sm:col-span-4">
          {cepStatus === 'loading' && <span className="text-faint">Buscando endereço…</span>}
          {cepStatus === 'error' && <span className="text-danger">CEP não encontrado</span>}
          {cepStatus === 'ok' && (
            <span className="font-medium text-forest">
              ✓ {form.city}/{form.state}
            </span>
          )}
          <a
            href="https://buscacepinter.correios.com.br/app/endereco/index.php"
            target="_blank"
            rel="noreferrer"
            className="ml-auto whitespace-nowrap text-forest underline"
          >
            Não sei meu CEP
          </a>
        </div>
        <Field label="Rua / Avenida" value={form.street} onChange={set('street')} required className="col-span-6 sm:col-span-4" />
        <Field label="Número" value={form.number} onChange={set('number')} required className="col-span-6 sm:col-span-2" />
        <Field label="Complemento" value={form.complement} onChange={set('complement')} placeholder="Apto, bloco (opcional)" className="col-span-6 sm:col-span-3" />
        <Field label="Bairro" value={form.neighborhood} onChange={set('neighborhood')} required className="col-span-6 sm:col-span-3" />
        <Field label="Cidade" value={form.city} onChange={set('city')} required className="col-span-6 sm:col-span-4" />
        <Field
          label="UF"
          value={form.state}
          onChange={(e) => setForm((current) => ({ ...current, state: e.target.value.toUpperCase().slice(0, 2) }))}
          required
          className="col-span-6 sm:col-span-2"
        />
      </div>
      <div className="flex gap-2.5">
        <Button type="submit" disabled={busy}>
          {busy ? 'Salvando...' : 'Salvar endereço'}
        </Button>
        {onCancel && (
          <Button variant="secondary" onClick={onCancel}>
            Cancelar
          </Button>
        )}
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
    cardHolder: 'TEST USER',
    cardNumber: '4242 4242 4242 4242',
    expiry: '12/30',
    cvv: '123',
  })
  const [busy, setBusy] = useState(false)

  const set = (field: keyof typeof card) => (e: { target: { value: string } }) =>
    setCard((current) => ({ ...current, [field]: e.target.value }))

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    if (busy || disabled) return
    setBusy(true)
    try {
      await onPay(card)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form id="payment-form" onSubmit={onSubmit} className="flex flex-col gap-3">
      <div className="grid grid-cols-2 gap-3">
        <Field label="Número do cartão" value={card.cardNumber} onChange={set('cardNumber')} required className="col-span-2" />
        <Field label="Nome impresso" value={card.cardHolder} onChange={set('cardHolder')} required className="col-span-2" />
        <Field label="Validade (MM/AA)" value={card.expiry} onChange={set('expiry')} required />
        <Field label="CVV" value={card.cvv} onChange={set('cvv')} required />
      </div>
      <details className="text-xs text-faint">
        <summary className="cursor-pointer">Cartões de teste</summary>
        <ul className="mt-1.5 list-disc pl-5 leading-relaxed">
          <li>4242 4242 4242 4242: aprovado (Visa)</li>
          <li>5555 5555 5555 4444: aprovado (Mastercard)</li>
          <li>4000 0000 0000 0002: recusado</li>
          <li>4000 0000 0000 9995: saldo insuficiente</li>
        </ul>
      </details>
      <Button type="submit" variant="accent" disabled={disabled || busy} className="lg:hidden">
        {busy ? 'Processando…' : 'Finalizar pagamento'}
      </Button>
    </form>
  )
}

export default function CheckoutPage() {
  const navigate = useNavigate()
  const { name, email } = useAuth()
  const { cart, loading: cartLoading } = useCart()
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
      navigate(`/orders/${order.id}/confirmed`)
    } catch (e) {
      setOrderError(errorMessage(e))
      summary.reload()
    }
  }

  if ((cartLoading && !cart) || (addresses.loading && !addresses.data)) return <Loading />

  if (!cart || cart.items.length === 0) {
    return (
      <Container width={1120} className="pt-9">
        <EmptyState>
          Sua sacola está vazia.
          <Link to="/" className="text-terra">
            Explorar produtos
          </Link>
        </EmptyState>
      </Container>
    )
  }

  const hasAddresses = (addresses.data?.length ?? 0) > 0
  const canPay = !!summary.data && !summary.loading && !summary.error

  return (
    <Container width={1120} className="pt-9">
      <div className="mb-5 flex flex-wrap items-center gap-3 text-[13px]">
        <Link to="/cart" className="flex items-center gap-1.5 text-forest">
          <span className="grid h-5 w-5 place-items-center rounded-full bg-forest text-[11px] text-cream">✓</span>
          Sacola
        </Link>
        <span className="h-px w-8 bg-edge" />
        <span className="flex items-center gap-1.5 font-semibold">
          <span className="grid h-5 w-5 place-items-center rounded-full bg-ink text-[11px] text-cream">2</span>
          Pagamento
        </span>
        <span className="h-px w-8 bg-edge" />
        <span className="flex items-center gap-1.5 text-[#9aa49e]">
          <span className="grid h-5 w-5 place-items-center rounded-full border border-[#c9c1b4] text-[11px]">3</span>
          Confirmação
        </span>
      </div>
      <h1 className="mb-7 font-serif text-[clamp(38px,5vw,52px)] leading-none font-normal">Pagamento</h1>

      <div className="flex flex-wrap items-start gap-10">
        <div className="flex flex-[1_1_520px] flex-col gap-8">
          <div className="flex items-center gap-3 rounded-xl bg-mint px-[18px] py-3.5 text-sm text-forest">
            <span className="grid h-7 w-7 flex-none place-items-center rounded-full bg-forest text-xs font-semibold text-cream">
              {(name ?? '·').charAt(0).toUpperCase()}
            </span>
            <span>
              Comprando como <strong>{name ?? '...'}</strong> · {email}
            </span>
          </div>

          <section className="flex flex-col gap-3.5">
            <SectionTitle>1. Endereço de entrega</SectionTitle>
            {addresses.error && <Alert type="error">{addresses.error}</Alert>}
            {hasAddresses && (
              <div className="flex flex-col gap-2.5">
                {addresses.data?.map((a) => (
                  <label
                    key={a.id}
                    className={`flex cursor-pointer items-start gap-3.5 rounded-xl border-[1.5px] px-4 py-3.5 text-sm transition-colors ${
                      a.id === addressId ? 'border-terra bg-terra-soft' : 'border-edge bg-paper'
                    }`}
                  >
                    <input
                      type="radio"
                      name="address"
                      checked={a.id === addressId}
                      onChange={() => setChosenAddressId(a.id)}
                      className="mt-1 accent-ink"
                    />
                    <span className="leading-relaxed">
                      <strong className="font-medium">{a.recipient}</strong>
                      <br />
                      {a.street}, {a.number}
                      {a.complement ? ` · ${a.complement}` : ''} · {a.neighborhood}
                      <br />
                      {a.city}/{a.state} · CEP {formatCep(a.cep)}
                    </span>
                  </label>
                ))}
              </div>
            )}
            {showForm || !hasAddresses ? (
              <NewAddressForm
                key={addresses.data?.length ?? 0}
                defaultRecipient={name ?? ''}
                onCancel={hasAddresses ? () => setShowForm(false) : undefined}
                onSaved={(address) => {
                  setShowForm(false)
                  setChosenAddressId(address.id)
                  addresses.reload()
                }}
              />
            ) : (
              <Button variant="secondary" className="self-start" onClick={() => setShowForm(true)}>
                + Novo endereço
              </Button>
            )}
          </section>

          <section className="flex flex-col gap-3.5">
            <SectionTitle>2. Envio</SectionTitle>
            {!addressId && (
              <div className="rounded-xl border border-dashed border-edge p-5 text-center text-sm text-faint">
                Informe seu endereço para ver as opções e prazos de entrega.
              </div>
            )}
            {quote.loading && <Loading text="Calculando frete…" />}
            {quote.error && <Alert type="error">{quote.error}</Alert>}
            {options?.map((option) => (
              <label
                key={option.method}
                className={`animate-fade-up flex cursor-pointer items-center gap-3.5 rounded-xl border-[1.5px] px-4 py-3.5 transition-colors ${
                  option.method === method ? 'border-terra bg-terra-soft' : 'border-edge bg-paper'
                }`}
              >
                <input
                  type="radio"
                  name="shipping"
                  checked={option.method === method}
                  onChange={() => setChosenMethod(option.method)}
                  className="accent-ink"
                />
                <div className="flex-1">
                  <div className="text-sm font-medium">{SHIPPING_LABEL[option.method]}</div>
                  <div className="text-[13px] text-faint">Em até {formatDays(option.estimatedDays)} após o envio</div>
                </div>
                <div className="text-sm font-semibold">{option.price === 0 ? 'Grátis' : formatBRL(option.price)}</div>
              </label>
            ))}
          </section>

          <section className="flex flex-col gap-3.5">
            <SectionTitle>3. Forma de pagamento</SectionTitle>
            <div className="rounded-xl border-[1.5px] border-terra bg-terra-soft px-3.5 py-3.5 text-center text-sm font-medium">
              Cartão
            </div>
            {orderError && <Alert type="error">{orderError}</Alert>}
            <PaymentForm disabled={!canPay} onPay={placeOrder} />
          </section>
        </div>

        <aside className="sticky top-[130px] flex max-w-[380px] flex-[1_1_300px] flex-col gap-3 rounded-2xl border border-line bg-paper p-6">
          <div className="mb-1 text-lg font-semibold">Seu pedido</div>
          {summary.loading && !summary.data && <Loading />}
          {summary.error && <Alert type="error">{summary.error}</Alert>}
          {(summary.data ?? null) && (
            <>
              {summary.data!.items.map((item) => (
                <div key={item.id} className="flex items-center gap-3">
                  <div className="relative flex-none">
                    <div className="h-16 w-[52px] overflow-hidden rounded-lg bg-sand-2">
                      <ProductImage seed={item.productVariationId} label={item.productName} src={item.imageUrl} />
                    </div>
                    <span className="absolute -top-1.5 -right-1.5 grid h-[18px] min-w-[18px] place-items-center rounded-full bg-ink text-[11px] text-cream">
                      {item.quantity}
                    </span>
                  </div>
                  <div className="min-w-0 flex-1 text-sm">
                    {item.productName}
                    <div className="text-xs text-faint">{variationLabel(item.size, item.color)}</div>
                  </div>
                  <div className="text-sm font-medium">{formatBRL(item.subtotal)}</div>
                </div>
              ))}
              <div className="flex justify-between border-t border-line pt-3.5 text-sm text-muted">
                <span>Subtotal</span>
                <span>{formatBRL(summary.data!.subtotal)}</span>
              </div>
              {summary.data!.discount > 0 && (
                <div className="flex justify-between text-sm text-forest">
                  <span>Desconto{summary.data!.couponCode ? ` (${summary.data!.couponCode})` : ''}</span>
                  <span>− {formatBRL(summary.data!.discount)}</span>
                </div>
              )}
              <div className="flex justify-between text-sm text-muted">
                <span>Frete</span>
                <span>{summary.data!.shippingPrice === 0 ? 'Grátis' : formatBRL(summary.data!.shippingPrice)}</span>
              </div>
              <div className="flex justify-between border-t border-line pt-3.5 text-lg font-semibold">
                <span>Total</span>
                <span>{formatBRL(summary.data!.total)}</span>
              </div>
            </>
          )}
          <button
            type="submit"
            form="payment-form"
            disabled={!canPay}
            className="lift mt-2 hidden cursor-pointer rounded-[10px] bg-terra py-3.5 text-[15px] font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50 lg:block"
          >
            Finalizar pagamento
          </button>
          <div className="text-center text-xs text-faint">Ambiente de teste: nenhum valor é cobrado de verdade.</div>
        </aside>
      </div>
    </Container>
  )
}
