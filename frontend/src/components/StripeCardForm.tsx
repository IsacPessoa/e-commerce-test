import { loadStripe, type Stripe } from '@stripe/stripe-js'
import { CardElement, Elements, useElements, useStripe } from '@stripe/react-stripe-js'
import { useState, type FormEvent } from 'react'
import { formatBRL } from '../lib/format'
import { Alert, Button } from './ui'

// One Stripe.js instance per key, created on first use. The library is loaded from Stripe's servers on purpose:
// the card number is typed into Stripe's own field and never touches this app or our backend.
const instances = new Map<string, Promise<Stripe | null>>()
function stripeFor(publishableKey: string) {
  let instance = instances.get(publishableKey)
  if (!instance) {
    instance = loadStripe(publishableKey)
    instances.set(publishableKey, instance)
  }
  return instance
}

function CardPayment({
  clientSecret,
  total,
  failure,
  onSubmitted,
}: {
  clientSecret: string
  total: number
  failure: string | null
  onSubmitted: () => void
}) {
  const stripe = useStripe()
  const elements = useElements()
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function pay(event: FormEvent) {
    event.preventDefault()
    const card = elements?.getElement(CardElement)
    if (!stripe || !card || busy) return
    setBusy(true)
    setError(null)
    const result = await stripe.confirmCardPayment(clientSecret, { payment_method: { card } })
    if (result.error) {
      // Declines, 3-D Secure failures and typos end up here. The order keeps waiting, so the customer can try again.
      setError(result.error.message ?? 'Não foi possível processar o cartão.')
    } else {
      // The money is confirmed by Stripe's webhook; the page picks the new status up by itself in a moment.
      onSubmitted()
    }
    setBusy(false)
  }

  return (
    <form onSubmit={pay} className="flex flex-col gap-3">
      <div className="rounded-[10px] border border-edge bg-paper px-3.5 py-3.5">
        <CardElement
          options={{
            hidePostalCode: true,
            style: { base: { fontSize: '16px', color: '#22302a', '::placeholder': { color: '#9aa39e' } } },
          }}
        />
      </div>
      {(error ?? failure) && <Alert type="error">{error ?? failure}</Alert>}
      <Button type="submit" variant="accent" disabled={!stripe || busy}>
        {busy ? 'Processando…' : `Pagar ${formatBRL(total)}`}
      </Button>
      <p className="text-xs text-faint">
        Ambiente de teste da Stripe: use 4242 4242 4242 4242, qualquer validade futura e qualquer CVC.
      </p>
    </form>
  )
}

export default function StripeCardForm(props: {
  publishableKey: string
  clientSecret: string
  total: number
  failure: string | null
  onSubmitted: () => void
}) {
  return (
    <Elements stripe={stripeFor(props.publishableKey)} options={{ locale: 'pt-BR' }}>
      <CardPayment
        clientSecret={props.clientSecret}
        total={props.total}
        failure={props.failure}
        onSubmitted={props.onSubmitted}
      />
    </Elements>
  )
}
