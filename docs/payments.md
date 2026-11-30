# Pagamentos

O pagamento é **assíncrono**, como numa loja de verdade: o pedido nasce *aguardando pagamento* e quem confirma o dinheiro é o
**provedor**, avisando por **webhook**. Há dois provedores atrás da mesma interface (`PaymentGateway`), escolhidos por
`app.payment.provider`:

| | `fake` (padrão) | `stripe` |
|---|---|---|
| Conta necessária | nenhuma | conta Stripe em modo teste |
| Cartão | digitado na loja; responde na hora | digitado no campo seguro da Stripe (o número **não passa pelo nosso servidor**); confirmado por webhook |
| Pix | sim, simulado (QR Code, prazo, botão que faz o papel do banco) | ainda não (exige conta Stripe do Brasil) |
| Usado em | demo, Docker, CI e testes | integração real em sandbox |

## O ciclo de vida de um pedido pago

```mermaid
stateDiagram-v2
    [*] --> AWAITING_PAYMENT: pedido criado<br/>(estoque e cupom reservados)
    AWAITING_PAYMENT --> PAID: webhook "pagamento confirmado"
    AWAITING_PAYMENT --> CANCELED: prazo de 30 min / cliente desiste /<br/>webhook "cancelado"
    PAID --> PROCESSING
    PROCESSING --> SHIPPED
    SHIPPED --> DELIVERED
    PAID --> CANCELED: estorno
    PROCESSING --> CANCELED: estorno
```

O estado do **dinheiro** é separado do estado da **entrega**: `payment_status` (`PENDING`, `PAID`, `CANCELED`, `REFUNDED`) ao lado de
`status`. Só o código de pagamento move um pedido para `PAID`: o admin não consegue marcar "pago" na mão (a API recusa).

1. **Criar o pedido** (`POST /api/orders`): numa transação, reserva o estoque e o cupom, grava o pedido `AWAITING_PAYMENT` e chama o
   provedor. Se algo falha, tudo volta atrás, inclusive o estoque. Cartão simulado aprovado vira `PAID` na hora.
2. **O cliente paga**: escaneia o Pix, ou confirma o cartão no navegador com o `clientSecret` que o servidor devolveu.
3. **O provedor avisa** (`POST /api/webhooks/stripe`): a assinatura é conferida, o evento é registrado e o pedido muda de estado.
4. **A página descobre sozinha**: consulta o pedido a cada 3 segundos e vira "Pedido confirmado" quando o webhook chega.
5. **Prazo**: um job (`PaymentExpiryJob`, a cada minuto) cancela pedidos não pagos após `app.payment.expiry-minutes` e devolve estoque e cupom.

## O que um webhook tem de aguentar

Provedores entregam cada evento **pelo menos uma vez**, fora de ordem e às vezes atrasado. Por isso:

- **Assinatura obrigatória.** O endpoint é público, então a assinatura é a única prova de que veio da Stripe. A conferência usa o corpo
  **cru** (HMAC-SHA256 de `"<t>.<corpo>"`), compara em tempo constante e recusa timestamp com mais de 5 minutos (repetição de
  requisição capturada). Sem segredo configurado, recusa tudo.
- **Idempotência.** O id de cada evento tratado fica em `payment_events`; o `INSERT ... ON CONFLICT DO NOTHING` é atômico, então dois
  envios do mesmo evento no mesmo instante resultam em **um** efeito. O registro e a mudança do pedido estão na **mesma transação**: se
  a mudança falha, o registro também volta atrás e a nova tentativa do provedor não é descartada como repetida.
- **Mesma trava de todo mundo.** O webhook, o cancelamento e o job de expiração travam o pedido com `SELECT ... FOR UPDATE` e
  **reavaliam o estado depois da trava**. Pagamento e prazo no mesmo instante terminam em um único estado coerente.
- **Pagamento depois do prazo.** Se o dinheiro chega depois que o pedido foi cancelado (e o estoque já voltou para a loja), o pedido
  **não ressuscita**: o valor é **estornado automaticamente** e a linha do tempo registra isso.
- **Responder 2xx para o que não interessa.** Evento de outro tipo ou de pagamento desconhecido é reconhecido (senão a Stripe
  repete por dias); só assinatura inválida (400) ou falha ao aplicar (500, para a Stripe tentar de novo) são recusadas.

## Testar com a Stripe de verdade (sandbox)

Precisa de uma conta Stripe em **modo teste** e da [Stripe CLI](https://docs.stripe.com/stripe-cli).

1. Copie `.env.example` para `.env` e preencha (o `.env` é ignorado pelo git):

   ```bash
   PAYMENT_PROVIDER=stripe
   STRIPE_SECRET_KEY=sk_test_...        # Dashboard > Developers > API keys
   STRIPE_PUBLISHABLE_KEY=pk_test_...
   STRIPE_WEBHOOK_SECRET=whsec_...      # impresso pelo passo 2
   ```

2. Encaminhe os webhooks da Stripe para a sua máquina (isto imprime o `whsec_...` para o `.env`):

   ```bash
   stripe listen --forward-to localhost:8088/api/webhooks/stripe
   ```

3. Suba a loja (`docker compose up --build`) e compre com um cartão de teste:

   | Cartão | Resultado |
   |---|---|
   | `4242 4242 4242 4242` | aprovado |
   | `4000 0000 0000 0002` | recusado (o pedido continua aguardando, dá para tentar outro cartão) |
   | `4000 0025 0000 3155` | exige autenticação 3-D Secure (o Stripe.js abre o desafio) |

   Qualquer validade futura e qualquer CVC.

Rodando fora do Docker, exporte as mesmas variáveis (ou passe `--app.payment.provider=stripe ...`) e aponte o `stripe listen` para a
porta do backend (`localhost:8085/api/webhooks/stripe`).

## Como isto é testado

- `PaymentsIT` (24 testes, com o provedor simulado e payloads **assinados como a Stripe assina**): pedido que espera e reserva o
  estoque, webhook que o liquida, repetição, repetição simultânea, assinatura forjada e adulterada, falha de cartão, cancelamento,
  expiração (estoque e cupom devolvidos), pagamento tardio estornado e **pagamento × prazo no mesmo instante**.
- `StripeSignatureTest` e `StripePaymentGatewayTest`: a verificação de assinatura (inclusive replay e cabeçalhos malformados) e as
  chamadas à API da Stripe contra um servidor falso (valor em centavos, chave de idempotência, erros).
- Quebrei o código de propósito para conferir que os testes pegam: sem o registro de idempotência, sem a trava de linha no job de
  expiração, sem a conferência de assinatura e sem o estorno do pagamento tardio. Em todos os casos a suíte falhou.
- Verificação manual no navegador: Pix (aguardar, pagar, virar "confirmado" sozinho), desistir de um pedido não pago e cartão
  instantâneo. Com `provider=stripe` apontado para um servidor Stripe falso local: a configuração, a chamada real à API
  (centavos, `brl`, `Idempotency-Key`, `Bearer`), o campo de cartão da Stripe renderizado e um webhook assinado por um HMAC
  calculado de forma independente (em Node) que o backend (Java) aceita.

**Ainda não foi exercitado contra a Stripe real:** `stripe.confirmCardPayment` com um `clientSecret` verdadeiro e os webhooks
originais da Stripe. Ficam para o seu primeiro teste com a conta sandbox.

## Decisões

- **Sem o SDK da Stripe.** São três chamadas REST; falar HTTP direto evita travar versão de SDK, deixa o adaptador testável com um
  servidor falso e mostra o que realmente passa pela rede. Trocar pelo SDK é mexer só em `StripePaymentGateway`.
- **O cartão nunca passa pelo nosso servidor** com a Stripe (PCI): o navegador envia direto à Stripe e só confirma com o `clientSecret`.
- **O pedido existe antes de chamar o provedor**, porque o pagamento aponta para ele e o webhook precisa encontrá-lo. Se a chamada
  falha, a transação inteira (estoque incluído) volta atrás.
- **Um pagamento por pedido.** Cartão recusado mantém o mesmo `PaymentIntent`, e o cliente tenta de novo na página do pedido.
- **Limite conhecido:** a chamada à Stripe acontece dentro da transação do pedido. Se o `commit` falhasse depois dela, sobraria um
  `PaymentIntent` sem pedido (inofensivo: ninguém o confirma). Um *outbox* resolveria; não vale a complexidade aqui.
- **A sacola é esvaziada** ao criar o pedido. Se o prazo vencer, o cliente precisa montar a sacola de novo.
