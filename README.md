# Ateliê — e-commerce completo (Spring Boot + React)

[![CI](https://github.com/IsacPessoa/e-commerce-test/actions/workflows/ci.yml/badge.svg)](https://github.com/IsacPessoa/e-commerce-test/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4.1-6db33f)
![React 19](https://img.shields.io/badge/React-19-61dafb)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-336791)

Loja de roupas de ponta a ponta: vitrine, carrinho, checkout (com ou sem conta), pedidos com rastreio,
promoções, cupons e um painel administrativo completo. Projeto de estudo e portfólio, feito para ser **lido e executado**:
sobe com um comando, tem testes de integração contra um PostgreSQL de verdade e documenta as decisões que importam.

![Vitrine](docs/screenshots/home.png)

## Rodar em um comando

Precisa só do Docker.

```bash
docker compose up --build
```

| O quê | Endereço |
|---|---|
| Loja | <http://localhost:8088> |
| E-mails enviados pela loja (Mailpit) | <http://localhost:8025> |

A primeira subida cria um catálogo de demonstração (8 produtos, 2 promoções, 4 cupons). Para entrar como administrador:
`admin@shop.local` / `admin12345` e abra **Painel admin**. Qualquer outra pessoa pode comprar sem conta.

Para testar o checkout:

| | |
|---|---|
| Cartão aprovado | `4242 4242 4242 4242` (qualquer validade futura e CVV) |
| Cartão recusado | `4000 0000 0000 0002` |
| Pix | escolha Pix no checkout e use o botão "Simular pagamento" (faz o papel do banco) |
| Cupons | `WELCOME10` (10%), `MENOS20` (R$ 20 em compras acima de R$ 100) |

> Por padrão o pagamento é **simulado**: nenhum cartão real é cobrado nem enviado a lugar nenhum, e não precisa de conta em nada.
> Para pagar de verdade em **modo teste da Stripe**, veja [`docs/payments.md`](docs/payments.md).
> Mude a porta da loja com `FRONTEND_PORT=9000 docker compose up --build` (ou use um arquivo `.env`, modelo em `.env.example`).

## O que tem

**Loja**
- Catálogo com variações (cor e tamanho), guia de medidas, busca, categorias, galeria de fotos e estoque em tempo real
- **Promoções ao vivo** (preço riscado, selo de desconto, contagem regressiva, página de ofertas) e **cupons**
- Carrinho e compra **sem login** (o carrinho do visitante é incorporado à conta quando ele entra)
- Cálculo de frete por CEP (consulta ViaCEP) e frete grátis acima de um valor
- Checkout com resumo, **cartão e Pix**, confirmação e **e-mails transacionais**
- **Pagamento assíncrono**: o pedido nasce aguardando pagamento (estoque reservado por 30 min), um **webhook** o confirma, e o prazo vencido devolve estoque e cupom. Provedor simulado ou **Stripe em modo teste**
- Acompanhamento do pedido com linha do tempo e código de rastreio; visitantes acompanham por um link assinado
- Cadastro, login e recuperação de senha

**Painel administrativo**
- **Resumo**: vendas, ticket médio, comparação com o período anterior, gráfico diário, pendências, mais vendidos, estoque baixo
- Produtos, variações, **fotos** (upload validado, ordem, exclusão) e **estoque** com histórico de movimentações
- **Pedidos**: lista com filtros, detalhe e avanço de status (separar, enviar com código de rastreio, entregar, cancelar)
- Promoções (agendadas ou por categoria) e cupons

| | |
|---|---|
| ![Produto](docs/screenshots/produto.png)<br>**Produto com promoção e contagem regressiva** | ![Sacola](docs/screenshots/sacola.png)<br>**Sacola com barra de frete grátis e preço promocional** |
| ![Pix](docs/screenshots/pagamento-pix.png)<br>**Pedido aguardando o Pix (QR Code, prazo, reserva de estoque)** | ![Cartão na Stripe](docs/screenshots/pagamento-cartao-stripe.png)<br>**Cartão no campo seguro da Stripe (o número não passa pelo nosso servidor)** |
| ![Rastreio do pedido](docs/screenshots/pedido-rastreio.png)<br>**Acompanhamento por link assinado (sem conta)** | ![E-mails](docs/screenshots/mailpit.png)<br>**E-mails transacionais (Mailpit)** |
| ![Resumo do admin](docs/screenshots/admin-resumo.png)<br>**Admin: resumo de vendas** | ![Pedidos no admin](docs/screenshots/admin-pedidos.png)<br>**Admin: pedidos** |
| ![Produto no admin](docs/screenshots/admin-produto.png)<br>**Admin: variações, estoque e fotos** | ![Versão mobile](docs/screenshots/mobile-home.png)<br>**Versão mobile** |

## Arquitetura

```mermaid
flowchart LR
    B[Navegador] -->|HTTP| N["nginx<br/>(SPA + proxy /api)"]
    N -->|/api| A["Spring Boot 4<br/>Java 21"]
    A --> P[("PostgreSQL 16<br/>Flyway V1–V14")]
    A -->|SMTP| M[Mailpit]
    A --> F[("Volume de fotos<br/>FileStorage")]
    A <-->|"cria o pagamento / webhook assinado"| S["Stripe (sandbox)<br/>ou provedor simulado"]
    B -.->|"cartão direto na Stripe.js"| S
```

- **Backend** (`backend/`): API REST em camadas (controller → service → repository), Spring Security com JWT, JPA/Hibernate com
  esquema versionado pelo Flyway (o Hibernate só **valida**), Bean Validation, e-mails assíncronos acionados por eventos.
- **Frontend** (`frontend/`): React 19 + TypeScript + Vite + Tailwind v4, sem biblioteca de UI. Estado por contextos
  (conta, catálogo, carrinho) e um `useFetch` com *stale-while-revalidate*.
- Em produção o nginx serve o frontend e repassa `/api` ao backend: tudo na **mesma origem**, sem CORS.

## Decisões técnicas que valem a conversa

- **Estoque é um livro-razão.** O saldo nunca é editado: cada venda, reposição, perda ou correção é uma linha em
  `stock_movements`, e `saldo = soma(movimentos)` é verificado nos testes. A baixa usa `UPDATE ... WHERE estoque >= qtd`, atômico,
  então **dois clientes não compram a última unidade**.
- **Concorrência tratada no banco, não na memória.** Trava de linha (`SELECT ... FOR UPDATE`) em pedidos e produtos, contador de uso
  de cupom atômico, `INSERT ... ON CONFLICT DO NOTHING` na criação do carrinho. Há testes que disparam as corridas em várias
  threads no mesmo instante.
- **Carrinho de visitante sem guardar o segredo.** O navegador gera um token aleatório de 256 bits; o servidor guarda só o
  **SHA-256**. Ao entrar na conta, o carrinho é mesclado (limitado ao estoque) e apagado.
- **Link de pedido para visitante sem tabela de tokens.** `{id}.{HMAC-SHA256}`: o servidor valida a assinatura e não guarda nada.
- **Preços congelados no pedido.** O pedido grava preço de tabela, preço pago e nome da promoção por item, então mudar ou apagar
  a promoção não altera o histórico. O checkout envia o total que o cliente viu (`expectedTotal`); se o preço mudou no meio do
  caminho, o servidor responde **409** em vez de cobrar outro valor.
- **Promoção calculada na hora**, sem copiar preço para as variações: não há agendador nem dado velho quando o prazo termina.
- **Segurança básica de serviço público** ([`docs/security.md`](docs/security.md)): perfil `prod` que **se recusa a iniciar** com segredo
  fraco ou de desenvolvimento, limite de tentativas (login por conta e por endereço, cadastro, reset de senha, compra de visitante) com
  `429` e `Retry-After`, login que gasta o mesmo tempo para e-mail desconhecido, CSP e cabeçalhos no nginx, Dependabot.
- **Pagamento assíncrono e idempotente.** O pedido nasce `AWAITING_PAYMENT` com estoque e cupom reservados; o provedor confirma por
  **webhook** (assinatura HMAC conferida em tempo constante, com tolerância de tempo contra replay). Cada evento é registrado com
  `INSERT ... ON CONFLICT DO NOTHING` na mesma transação que o aplica, então repetição, repetição simultânea e retry do provedor são
  inofensivos. Pagamento que chega depois do prazo é **estornado**, e pagamento × prazo no mesmo instante termina em um estado coerente
  (testado em paralelo). Detalhes e diagrama em [`docs/payments.md`](docs/payments.md).
- **Upload de foto validado pelo conteúdo** (bytes mágicos, arquivo truncado, dimensões, SVG recusado), nome gerado e limite por produto.
- **O papel do usuário é lido do banco a cada requisição**, não do token: rebaixar um administrador vale na hora.

## Testes

```bash
cd backend
./mvnw test      # unitários, ~1 s, sem Docker
./mvnw verify    # + integração com PostgreSQL 16 real (Testcontainers), ~25 s
```

Mais de 220 testes. Os de integração sobem a **aplicação inteira** contra um PostgreSQL em contêiner, constroem o banco do zero pelas
migrações e nunca tocam o banco de desenvolvimento. Os de concorrência foram validados por **mutação** (quebrei o código de propósito
e conferi que o teste falha). Detalhes em [`docs/testing.md`](docs/testing.md).

O CI ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) roda a suíte completa, o lint e o build do frontend e um **teste de fumaça
da stack Docker** (sobe tudo, consulta o catálogo pelo proxy e entra como administrador).

## Desenvolvimento local

Suba só a infraestrutura e rode backend e frontend fora do Docker:

```bash
docker compose up -d postgres mailpit

# backend (porta 8085, a que o proxy do Vite espera)
cd backend
./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8085

# frontend
cd frontend
npm ci
npm run dev        # http://localhost:5173
```

Para criar o catálogo de demonstração no ambiente local (só age se não houver nenhum produto):

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--server.port=8085 --app.demo-data.enabled=true"
```

## Estrutura

```
backend/    API Spring Boot (controller, service, repository, entity, dto, security, storage) + testes
frontend/   SPA React (pages, components, cart, catalog, auth, lib) + nginx.conf e Dockerfile
docs/       testing.md (testes), payments.md (pagamento e webhooks), security.md (segurança) e design-backlog.md
.github/    pipeline de CI
```

## Limitações assumidas

É um projeto de aprendizado, e isto está **fora** do escopo atual:

- Pix só no provedor simulado (o Pix real na Stripe exige conta do Brasil); sem boleto nem parcelamento. O adaptador da Stripe foi
  verificado contra um servidor falso e payloads assinados, **não** contra a Stripe real (ver `docs/payments.md`)
- Frete calculado por região e valor, sem integração com transportadora
- Os segredos de desenvolvimento estão no repositório de propósito (perfil `dev`); em produção use `SPRING_PROFILES_ACTIVE=prod`.
  Sem 2FA, sem renovação de token e com limites de tentativa em memória (uma instância). O que fica de fora está em `docs/security.md`
- Fotos em disco local (a interface `FileStorage` já isola isso para trocar por S3)
- Textos de linha do tempo e e-mails em inglês; a interface é em português

O que está planejado e o que o design ainda pede estão em [`docs/design-backlog.md`](docs/design-backlog.md).
