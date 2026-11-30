import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, errorMessage } from '../api/client'
import type {
  Address,
  CepInfo,
  CheckoutSummary,
  Order,
  PaymentConfig,
  PaymentMethod,
  ShippingEstimate,
  ShippingMethod,
  ShippingQuote,
} from '../api/types'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'
import ProductImage from '../components/ProductImage'
import { PriceTag } from '../components/PromoParts'
import { Alert, Button, Container, EmptyState, Field, Loading } from '../components/ui'
import { useFetch } from '../hooks/useFetch'
import {
  formatBRL,
  formatCep,
  formatDays,
  maskCep,
  PAYMENT_METHOD_LABEL,
  SHIPPING_LABEL,
  variationLabel,
} from '../lib/format'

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

type AddressInput = typeof EMPTY_ADDRESS
type CepStatus = 'idle' | 'loading' | 'ok' | 'error'

function SectionTitle({ children }: { children: string }) {
  return <div className="text-base font-semibold">{children}</div>
}

function NewAddressForm({
  defaultRecipient,
  persist = true,
  initial,
  submitLabel,
  onSaved,
  onCancel,
}: {
  defaultRecipient: string
  /** true: saves the address in the account. false (visitor): nothing is saved, the values are handed back. */
  persist?: boolean
  initial?: AddressInput
  submitLabel?: string
  onSaved: (values: AddressInput, saved?: Address) => void
  onCancel?: () => void
}) {
  const [form, setForm] = useState<AddressInput>(initial ?? { ...EMPTY_ADDRESS, recipient: defaultRecipient })
  const [cepStatus, setCepStatus] = useState<CepStatus>(initial ? 'ok' : 'idle')
  const [lookedUp, setLookedUp] = useState(initial ? initial.cep.replace(/\D/g, '') : '')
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
    // Left empty, the recipient is the buyer themselves.
    const values = { ...form, recipient: form.recipient.trim() || defaultRecipient.trim() }
    try {
      if (!persist) {
        onSaved(values)
        return
      }
      const saved = await api<Address>('/api/addresses', {
        body: { ...values, label: null, complement: values.complement || null },
      })
      onSaved(values, saved)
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
        <Field
          label="Nome de quem recebe"
          value={form.recipient}
          onChange={set('recipient')}
          placeholder={defaultRecipient}
          required={!defaultRecipient.trim()}
          className="col-span-6"
        />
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
          {busy ? 'Salvando...' : (submitLabel ?? 'Salvar endereço')}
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

type PaymentInput = { method: PaymentMethod; cardHolder?: string; cardNumber?: string; expiry?: string; cvv?: string }

/**
 * The payment step. What it asks depends on the provider: with the simulated one the card is typed here; with
 * Stripe the card goes straight to Stripe on the next screen (it never passes through this app), and Pix is just
 * a code shown after the order is placed.
 */
function PaymentForm({
  config,
  method,
  disabled,
  onPay,
}: {
  config: PaymentConfig | undefined
  method: PaymentMethod
  disabled: boolean
  onPay: (payment: PaymentInput) => Promise<void>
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

  const typesCardHere = method === 'CARD' && config?.provider === 'FAKE'

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    if (busy || disabled) return
    setBusy(true)
    try {
      await onPay(typesCardHere ? { method, ...card } : { method })
    } finally {
      setBusy(false)
    }
  }

  return (
    <form id="payment-form" onSubmit={onSubmit} className="flex flex-col gap-3">
      {typesCardHere && (
        <>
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
        </>
      )}
      {method === 'CARD' && config?.provider === 'STRIPE' && (
        <p className="rounded-xl bg-sand-2 px-4 py-3 text-sm leading-relaxed text-muted">
          Você digita o cartão na próxima tela, direto no campo seguro da Stripe. O número não passa por este site.
        </p>
      )}
      {method === 'PIX' && (
        <p className="rounded-xl bg-sand-2 px-4 py-3 text-sm leading-relaxed text-muted">
          Depois de finalizar, mostramos o QR Code e o código copia e cola. Seus itens ficam reservados por{' '}
          {config?.expiryMinutes ?? 30} minutos.
        </p>
      )}
      <Button type="submit" variant="accent" disabled={disabled || busy} className="lg:hidden">
        {busy ? 'Processando…' : submitLabel(method, config)}
      </Button>
    </form>
  )
}

function submitLabel(method: PaymentMethod, config: PaymentConfig | undefined) {
  return method === 'CARD' && config?.provider === 'FAKE' ? 'Finalizar pagamento' : 'Finalizar pedido'
}

export default function CheckoutPage() {
  const navigate = useNavigate()
  const { token, name, email } = useAuth()
  const isGuest = !token
  const { cart, loading: cartLoading } = useCart()
  const addresses = useFetch<Address[]>(isGuest ? null : '/api/addresses')

  const [chosenAddressId, setChosenAddressId] = useState<number | null>(null)
  const [chosenMethod, setChosenMethod] = useState<ShippingMethod | null>(null)
  const [showForm, setShowForm] = useState(false)
  const [orderError, setOrderError] = useState<string | null>(null)

  // Visitor: contact and address are typed here and sent with the order; nothing is saved before paying.
  const [contact, setContact] = useState({ name: '', email: '' })
  const [guestAddress, setGuestAddress] = useState<AddressInput | null>(null)
  const [editingAddress, setEditingAddress] = useState(false)

  const addressId = chosenAddressId ?? addresses.data?.[0]?.id ?? null
  const guestState = guestAddress?.state.toUpperCase() ?? null
  const hasDestination = isGuest ? !!guestState : !!addressId

  // Shipping depends only on the state (UF) and the order value, for both kinds of customer.
  const quote = useFetch<ShippingQuote>(!isGuest && addressId ? `/api/shipping/options?addressId=${addressId}` : null)
  const guestQuote = useFetch<ShippingEstimate>(
    isGuest && guestState && cart ? `/api/shipping/by-state?state=${guestState}&orderValue=${cart.total}` : null,
  )
  const shippingQuote = isGuest ? guestQuote : quote
  const options = shippingQuote.data?.options
  const method = options?.some((o) => o.method === chosenMethod) ? chosenMethod : (options?.[0]?.method ?? null)

  const summaryPath = !method
    ? null
    : isGuest
      ? guestState
        ? `/api/checkout/summary?state=${guestState}&shippingMethod=${method}`
        : null
      : addressId
        ? `/api/checkout/summary?addressId=${addressId}&shippingMethod=${method}`
        : null
  const summary = useFetch<CheckoutSummary>(summaryPath)

  const paymentConfig = useFetch<PaymentConfig>('/api/payments/config')
  const methods = paymentConfig.data?.methods ?? ['CARD']
  const [chosenPayment, setChosenPayment] = useState<PaymentMethod>('CARD')
  const paymentMethod = methods.includes(chosenPayment) ? chosenPayment : methods[0]

  const contactOk = !isGuest || (contact.name.trim().length > 1 && /^\S+@\S+\.\S+$/.test(contact.email.trim()))

  async function placeOrder(payment: PaymentInput) {
    setOrderError(null)
    if (!contactOk) {
      setOrderError('Informe seu nome e um e-mail válido para receber o pedido.')
      return
    }
    try {
      const body =
        isGuest && guestAddress
          ? {
              address: { ...guestAddress, label: null, complement: guestAddress.complement || null },
              guest: { name: contact.name.trim(), email: contact.email.trim() },
              shippingMethod: method,
              expectedTotal: summary.data?.total,
              payment,
            }
          : { addressId, shippingMethod: method, expectedTotal: summary.data?.total, payment }
      const order = await api<Order>('/api/orders', { body })
      // A visitor has no "my orders": the signed link is how they get back to this order.
      navigate(order.accessToken ? `/pedido/${order.accessToken}/confirmado` : `/orders/${order.id}/confirmed`)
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
  const canPay = !!summary.data && !summary.loading && !summary.error && contactOk && hasDestination
  const step = isGuest ? 1 : 0 // a visitor has one extra section (their details), so the numbers shift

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
          {isGuest ? (
            <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 rounded-xl bg-sand px-[18px] py-3.5 text-sm">
              <span>
                Você está comprando <strong>sem cadastro</strong>. Sem senha, só os dados da entrega.
              </span>
              <Link to="/login?next=/checkout" className="font-medium text-forest underline">
                Já tem conta? Entrar
              </Link>
            </div>
          ) : (
            <div className="flex items-center gap-3 rounded-xl bg-mint px-[18px] py-3.5 text-sm text-forest">
              <span className="grid h-7 w-7 flex-none place-items-center rounded-full bg-forest text-xs font-semibold text-cream">
                {(name ?? '·').charAt(0).toUpperCase()}
              </span>
              <span>
                Comprando como <strong>{name ?? '...'}</strong> · {email}
              </span>
            </div>
          )}

          {isGuest && (
            <section className="flex flex-col gap-3.5">
              <SectionTitle>1. Seus dados</SectionTitle>
              <div className="grid gap-3 sm:grid-cols-2">
                <Field
                  label="Nome completo"
                  value={contact.name}
                  onChange={(e) => setContact((c) => ({ ...c, name: e.target.value }))}
                  autoComplete="name"
                  maxLength={255}
                  required
                />
                <Field
                  label="E-mail"
                  type="email"
                  value={contact.email}
                  onChange={(e) => setContact((c) => ({ ...c, email: e.target.value }))}
                  autoComplete="email"
                  maxLength={255}
                  hint="Enviamos aqui a confirmação e o link para acompanhar o pedido."
                  required
                />
              </div>
            </section>
          )}

          {isGuest ? (
          <section className="flex flex-col gap-3.5">
              <SectionTitle>2. Endereço de entrega</SectionTitle>
              {guestAddress && !editingAddress ? (
                <div className="flex items-start gap-3.5 rounded-xl border-[1.5px] border-terra bg-terra-soft px-4 py-3.5 text-sm">
                  <span className="flex-1 leading-relaxed">
                    <strong className="font-medium">{guestAddress.recipient}</strong>
                    <br />
                    {guestAddress.street}, {guestAddress.number}
                    {guestAddress.complement ? ` · ${guestAddress.complement}` : ''} · {guestAddress.neighborhood}
                    <br />
                    {guestAddress.city}/{guestAddress.state.toUpperCase()} · CEP {guestAddress.cep}
                  </span>
                  <button
                    type="button"
                    onClick={() => setEditingAddress(true)}
                    className="cursor-pointer text-[13px] font-medium text-forest underline"
                  >
                    Alterar
                  </button>
                </div>
              ) : (
                <NewAddressForm
                  persist={false}
                  initial={guestAddress ?? undefined}
                  defaultRecipient={contact.name}
                  submitLabel="Usar este endereço"
                  onCancel={guestAddress ? () => setEditingAddress(false) : undefined}
                  onSaved={(values) => {
                    setGuestAddress(values)
                    setEditingAddress(false)
                  }}
                />
              )}
            </section>
          ) : (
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
                onSaved={(_values, saved) => {
                  setShowForm(false)
                  if (saved) setChosenAddressId(saved.id)
                  addresses.reload()
                }}
              />
            ) : (
              <Button variant="secondary" className="self-start" onClick={() => setShowForm(true)}>
                + Novo endereço
              </Button>
            )}
          </section>
          )}

          <section className="flex flex-col gap-3.5">
            <SectionTitle>{`${2 + step}. Envio`}</SectionTitle>
            {!hasDestination && (
              <div className="rounded-xl border border-dashed border-edge p-5 text-center text-sm text-faint">
                Informe seu endereço para ver as opções e prazos de entrega.
              </div>
            )}
            {shippingQuote.loading && <Loading text="Calculando frete…" />}
            {shippingQuote.error && <Alert type="error">{shippingQuote.error}</Alert>}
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
            <SectionTitle>{`${3 + step}. Forma de pagamento`}</SectionTitle>
            <div className="flex gap-2.5">
              {methods.map((m) => (
                <button
                  key={m}
                  type="button"
                  onClick={() => setChosenPayment(m)}
                  aria-pressed={paymentMethod === m}
                  className={`flex-1 cursor-pointer rounded-xl border-[1.5px] px-3.5 py-3.5 text-center text-sm font-medium transition-colors ${
                    paymentMethod === m ? 'border-terra bg-terra-soft' : 'border-edge bg-paper hover:border-ink'
                  }`}
                >
                  {PAYMENT_METHOD_LABEL[m]}
                </button>
              ))}
            </div>
            {orderError && <Alert type="error">{orderError}</Alert>}
            <PaymentForm config={paymentConfig.data} method={paymentMethod} disabled={!canPay} onPay={placeOrder} />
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
                  <PriceTag
                    sale={item.subtotal}
                    list={item.listPrice * item.quantity}
                    className="flex-none justify-end text-right text-sm"
                    saleClassName="font-medium"
                  />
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
            {submitLabel(paymentMethod, paymentConfig.data)}
          </button>
          <div className="text-center text-xs text-faint">Ambiente de teste: nenhum valor é cobrado de verdade.</div>
        </aside>
      </div>
    </Container>
  )
}
