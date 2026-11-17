# Backlog do design Ateliê

O que o design (`Loja v3`) mostra e o backend ainda **não** tem. Cada item diz o que o design pede, como está hoje, o que falta e do que depende.

Legenda de esforço: **P** (pequeno, até meio dia), **M** (médio, 1 a 2 dias), **G** (grande, vários dias).

## Já aplicado com adaptação (para saber o que mudou em relação ao protótipo)

| Item do design | Como ficou hoje |
|---|---|
| Parcelamento "Até 10x sem juros" na barra de topo | Removido (o checkout não parcela) |
| Avaliações (estrelas e contagem) | Removidas (sem dado real, não vamos inventar) |
| Acordeão "Composição e cuidados" | Só "Descrição" e "Entrega e trocas" |
| Subcategorias (chips: Camisetas, Malhas...) | Não existem, só categoria |
| Textos de categoria (kicker, descrição, banner) | **Fixos no front** (`lib/catalog.ts`), ver item 12 |
| Frete grátis a partir de R$ 300 | Constante **duplicada** no front (`FREE_SHIPPING_FROM`) e no backend |
| Preço mínimo de senha | 8 caracteres (o design dizia 6) |

## Prioridade alta

### 1. Fotos de produto (esforço G)
- **Design**: galeria com 3 miniaturas e imagem principal; cards, banners de categoria, sacola, checkout e pedido mostram a foto.
- **Hoje**: placeholder com a inicial do produto (`ProductImage`).
- **Falta**: tabela `product_images` (produto, variação opcional para foto por cor, posição, principal), upload com validação de tipo/tamanho e nome gerado, interface `FileStorage` (disco local, depois MinIO). Incluir `productId` e `imageUrl` em `CartItemResponse`, `OrderItem`, e no resumo do checkout (hoje só têm `productVariationId`/`sku`).
- **Depende de**: nada. É o passo 3 do plano do admin.

### 2. Promoções e ofertas (esforço G)
- **Design**: preço "de/por", selo `-X%`, página **Ofertas**, seção "Ofertas da semana" na home com **contagem regressiva**, filtro "Somente ofertas", ordenação "Maior desconto".
- **Hoje**: nada. Só existe cupom.
- **Falta**: modelo de preço promocional (por exemplo `compare_at_price` na variação, ou tabela `promotions` com início/fim e escopo produto/categoria), cálculo do desconto percentual, endpoint de ofertas, data de término da semana. O pedido precisa **congelar** o preço original e o promocional. Definir a regra de **cumulatividade com cupom**.
- **Depende de**: item 1 (as ofertas ficam fracas sem foto). É o "resto do Marco 5".

### 3. Telas de administração (esforço G)
- **Design**: não mostra (é só a loja), mas é o que dá vida aos itens 1, 2, 12 e 13.
- **Falta**: `/admin` com produtos e variações, estoque e histórico, upload de fotos, **lista de todos os pedidos** com filtro por status (hoje o admin só enxerga os próprios pedidos), e depois promoções e categorias. As APIs de catálogo e estoque já existem (passos 1 e 2).

## Prioridade média

### 4. Pix (esforço M a G)
- **Design**: aba Pix com QR code, **5% de desconto**, "R$ X no Pix" no produto.
- **Falta**: método de pagamento Pix no gateway fake, pedido que nasce **aguardando pagamento** (novo status `AWAITING_PAYMENT`), confirmação assíncrona (endpoint que simula o webhook), expiração, e a regra do desconto de 5% (guardar no pedido).

### 5. Boleto (esforço M)
- **Design**: "gerado após finalizar o pedido, compensação em até 3 dias úteis".
- **Falta**: mesmo mecanismo do Pix (pagamento assíncrono), mais geração de linha digitável fake e vencimento. Compartilha o trabalho de pedido aguardando pagamento com o item 4.

### 6. Parcelamento no cartão (esforço M)
- **Design**: "10x de R$ X sem juros" nos cards, no produto e no carrinho, e seletor de parcelas no cartão.
- **Falta**: campo `installments` no pedido e no `PaymentRequest`, regra (até quantas vezes, valor mínimo da parcela, com ou sem juros), e exibição só onde fizer sentido.

### 7. Checkout sem login e carrinho de visitante (esforço M a G)
- **Design**: o visitante monta a sacola e paga sem conta ("Já tem conta? Entre para preencher mais rápido").
- **Hoje**: sacola e pedido exigem login. Ao adicionar sem entrar, guardamos o item e retomamos depois do login.
- **Falta**: carrinho local para visitante com **merge** ao entrar, ou pedido de visitante (nome, e-mail, endereço, sem usuário), e como o visitante acompanha o pedido (link por e-mail).

### 8. Dados de identificação: CPF e celular (esforço P a M)
- **Design**: campos CPF e celular na etapa "Identificação".
- **Falta**: colunas no usuário (ou no pedido), validação de CPF (dígitos verificadores) e máscara. **Cuidado com LGPD**: guardar só o necessário.

### 9. Código de rastreio (esforço P)
- **Design**: a confirmação diz "enviamos... o código de rastreio para o seu e-mail".
- **Falta**: campo `tracking_code` e transportadora no pedido, preenchido quando vai para `SHIPPED` (a ação de admin pede o código), mostrado na tela do pedido e no e-mail de envio.

### 10. Retirar na loja (esforço M)
- **Design**: opção "Retirar na loja, pronto em 2 horas" (só para SP).
- **Falta**: novo método de envio (`RETIRADA`), cadastro de pontos de retirada, regra por UF, e status/fluxo de "pronto para retirada".

### 11. Avaliações de produto (esforço M)
- **Design**: estrelas, nota média e "N avaliações".
- **Falta**: tabela `reviews` (nota, texto, usuário, produto), regra de **só quem comprou avalia**, média por produto, moderação. Depois, exibir no card e na página do produto.

### 12. Categorias como entidade (esforço M)
- **Design**: cada categoria tem *kicker*, descrição e banner ("Vista-se bem", "Passo a passo"...), e **subcategorias** viram chips.
- **Hoje**: `category` é um texto livre no produto, e os textos moram no código do front.
- **Falta**: tabela `categories` (nome, slug, kicker, descrição, banner, categoria pai), produto com FK, migração dos textos atuais e CRUD no admin. Evita também categorias duplicadas por erro de digitação ("Vestuário" × "Vestuario").

## Prioridade baixa

### 13. Selos "Novo" e "Mais vendido" (esforço P)
- **Falta**: "Novo" pode sair de `created_at` (por exemplo, menos de 30 dias). "Mais vendido" precisa de uma agregação de vendas por produto (consulta ou coluna materializada).

### 14. Composição e cuidados (esforço P)
- **Design**: acordeão "Composição e cuidados".
- **Falta**: campos `composition` e `care` no produto (e no formulário do admin).

### 15. Login social e "Lembrar de mim" (esforço M a G)
- **Design**: botões Google e Apple, e a caixa "Lembrar de mim".
- **Falta**: OAuth2 (precisa de credenciais reais de cada provedor, então não cabe no "tudo offline"), e *refresh token* para o "lembrar de mim" (hoje o JWT dura 1 hora).

### 16. Newsletter e cupom de primeira compra (esforço M)
- **Design**: rodapé com "10% off na primeira compra".
- **Falta**: tabela de assinantes, e-mail de boas-vindas, e uma regra de cupom **"uma vez por cliente"** (a regra por usuário nunca foi feita, depende da tabela de usos do cupom).

### 17. Páginas institucionais e trocas (esforço M)
- **Design**: rodapé com Trocas e devoluções, Prazos de entrega, Formas de pagamento, Fale conosco; "Troca grátis em 30 dias"; Termos e Política de privacidade no login.
- **Hoje**: são só textos sem link.
- **Falta**: páginas estáticas e, se a promessa de troca for para valer, **um fluxo de devolução** (solicitação, aprovação, estorno ou novo envio).

### 18. Prazos de entrega em faixa de dias úteis (esforço P)
- **Design**: "3 a 5 dias úteis". **Hoje**: um número só ("5 dias").
- **Falta**: trocar `estimatedDays` por mínimo e máximo, e decidir se conta dias úteis.

### 19. Tabela de frete do design (esforço P)
- O protótipo usa outros valores (SE R$ 18,90, S R$ 22,90, expresso = base × 1,8 + 0,90). O backend usa a própria tabela. Decidir qual vale e alinhar.

### 20. Busca e paginação no servidor (esforço M)
- **Hoje**: busca, filtros e ordenação rodam no navegador sobre o catálogo inteiro. Funciona para dezenas de produtos.
- **Falta**: `GET /api/products?q=&category=&minPrice=&sort=&page=`, índice de busca, e paginação (a lista de pedidos também não pagina).

## Dívidas técnicas que o design expôs

- **Mensagens de erro do backend em inglês** aparecem dentro de uma interface em português. Solução: o backend devolver um **código de erro** (`INSUFFICIENT_STOCK`, `COUPON_EXPIRED`...) e o front traduzir.
- **Configurações da loja duplicadas** (limite de frete grátis, textos da barra de topo): expor um endpoint `/api/store-settings` para ter uma fonte só.
- **Texto do hero ("Coleção Outono 2026") e imagens do hero e do login** estão fixos no código. Passam a ser configuráveis junto com o item 12.
