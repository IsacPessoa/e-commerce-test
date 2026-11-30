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

### 1. Fotos de produto ✅ feito (restam detalhes)
- **Feito (passo 3 do admin)**: tabela `product_images`, interface `FileStorage` com implementação em disco (`backend/uploads/`, ignorada no git), upload só para admin (`POST /api/admin/products/{id}/images`), reordenar (`PUT .../images/order`, a primeira é a principal) e apagar. Validação pelo **conteúdo** do arquivo (JPEG/PNG/WebP, SVG recusado), limite de 5 MB, 8 fotos por produto, até 8000 px por lado, arquivo truncado recusado, nome gerado (UUID). Servidas publicamente em `/api/images/{chave}` com cache de 1 ano. `productId` e `imageUrl` já vêm no carrinho, resumo do checkout e pedido. A loja mostra as fotos (cards, categorias, galeria com miniaturas, sacola, checkout, pedido), com o placeholder como fallback.
- **Falta**:
  - Tela de upload no `/admin` (passo 4). Até lá o upload é por `curl`.
  - **Foto por cor** (a variação de cor trocar a foto principal). Hoje a foto é do produto, não da variação.
  - Miniaturas e redimensionamento (hoje serve o original, até 5 MB; ideal gerar versões menores) e conversão para WebP.
  - Trocar o disco local por MinIO/S3 (só escrever outra implementação de `FileStorage`).
  - Fotos órfãs: se o processo cair entre gravar o arquivo e confirmar a transação, sobra um arquivo sem linha no banco (limpeza periódica comparando disco x tabela).
  - A lista de pedidos (`OrderSummaryResponse`) não traz foto.

### 2. Promoções e ofertas ✅ feito (restam detalhes)
- **Feito**: tabela `promotions` (nome, **% de desconto de 1 a 90**, início e fim opcionais, ativa/desativada) valendo para **produtos escolhidos e/ou uma categoria inteira**. O preço de venda é **calculado na hora** a partir do preço de tabela (nada copiado para as variações, então não há agendador nem dado velho quando o prazo vira). Se várias promoções cobrem o mesmo produto, **vale a de maior desconto** (não se somam; empate: a que termina antes). Vitrine: preço riscado, selo `−X%`, faixa com **contagem regressiva** no produto (quando falta menos de uma semana), página **/ofertas** (ordenar por maior desconto / preço), seção "Ofertas da semana" na home, link "Ofertas" no menu (só aparece quando há oferta), filtro **"Somente ofertas"** e ordenação "Maior desconto" nas categorias. Sacola, resumo do checkout e pedido mostram o preço normal riscado e "Você economizou". Admin: aba **Promoções** (criar, editar, agendar, ativar/desativar, excluir).
- **Regras**: o **cupom incide sobre o subtotal já com a promoção** (acumulam). O **pedido congela** o preço de tabela, o preço pago e o nome da promoção por item (`list_price`, `unit_price`, `promotion_name`), então excluir ou encerrar a promoção não muda pedidos antigos. O checkout manda o **total que o cliente viu** (`expectedTotal`); se um preço mudou no meio (promoção acabou), o servidor recusa com 409 em vez de cobrar outro valor.
- **Falta**: desconto em **valor fixo** (R$) e "leve 3 pague 2"; promoção por **variação** (hoje é por produto); promoção só para quem tem cupom/conta; **preço mínimo/margem** (nada impede 90% abaixo do custo); relatório de vendas por promoção no Resumo; "mais barato nos últimos 30 dias" (exigência legal de alguns mercados para anunciar desconto).

### 3. Telas de administração ✅ feito (restam promoções, categorias e cupons)
- **Feito (passo 4 do admin)**: `/admin` (só para ADMIN; o backend continua sendo a barreira real) com:
  - **Resumo** (`/admin`, `GET /api/admin/dashboard?days=&lowStock=`): vendas de hoje e dos últimos 7, 30 ou 90 dias com a variação contra o período anterior, pedidos, ticket médio, clientes novos e cancelados, gráfico de vendas por dia, o que precisa de atenção (pagos a separar, em separação a enviar, a caminho, parados há mais de 48 h, cada um com atalho para a lista de pedidos filtrada), os 5 mais vendidos e o estoque baixo (limite escolhível). "Vendas" são os pedidos **não cancelados**, pelo valor total (com frete). O dia vale pelo relógio do servidor.
  - **Produtos**: lista com foto, faixa de preço, estoque total, nº de fotos, ativar/desativar e filtro; criar produto com variações e estoque inicial; editar dados; editar variação (SKU, cor, tamanho, preço), ativar/desativar, adicionar variação.
  - **Estoque**: painel por variação com reposição, perda e correção (sempre como movimentação no ledger) e o histórico com autor, observação e link para o pedido.
  - **Fotos**: envio (várias de uma vez, texto alternativo opcional), reordenar (a primeira é a principal) e remover.
  - **Pedidos**: lista de **todos** os pedidos com filtro por status e paginação (`GET /api/admin/orders`), detalhe com cliente, itens, entrega, pagamento e linha do tempo (`GET /api/admin/orders/{id}`), e mudança de status com observação (só mostra as transições válidas). Substitui o painel antigo dentro do pedido.
- **Cupons (feito)**: aba **Cupons** no `/admin` (`/api/admin/coupons`): lista com status calculado no servidor (ativo, inativo, agendado, expirado, esgotado), criar, editar (tipo, valor, pedido mínimo, janela de validade, limite de usos), ativar/desativar e excluir. Regras: o **código não muda** (o pedido guarda o código como texto e o cancelamento devolve o uso por ele), só se **exclui** cupom que não está em nenhum pedido que ainda conta (senão desativa), e a edição nunca escreve o contador de usos (`@DynamicUpdate`), para não apagar compras simultâneas.
- **Falta**: cupom **por cliente** ("uma vez por pessoa", item 16), cupom restrito a produto ou categoria, **promoções** (item 2), **categorias** como entidade (item 12), **código de rastreio** na ação de enviar (item 9), busca e ordenação no servidor na lista de produtos (hoje filtra no navegador), paginação da lista de produtos, e papéis além de ADMIN/CUSTOMER.

## Prioridade média

### 4. Pix ✅ feito (restam detalhes)
- **Feito**: o pagamento virou **assíncrono** (ver [`docs/payments.md`](payments.md)): o pedido nasce `AWAITING_PAYMENT` com estoque e cupom reservados, e a confirmação chega por **webhook** idempotente. Pix no provedor simulado (QR Code, "copia e cola", prazo de 30 minutos, botão que simula o banco), expiração automática que devolve estoque e cupom, e reembolso automático de pagamento que chega depois do prazo.
- **Falta**: o **desconto de 5% no Pix** do design (guardar no pedido); Pix **real** na Stripe (exige conta Stripe do Brasil; hoje o adaptador da Stripe só faz cartão); aviso por e-mail antes de o prazo acabar.

### 5. Boleto (esforço M)
- **Design**: "gerado após finalizar o pedido, compensação em até 3 dias úteis".
- **Falta**: o mecanismo de pagamento assíncrono já existe (item 4); falta um método `BOLETO` no provedor, com linha digitável fake e vencimento em dias (e não em minutos).

### 6. Parcelamento no cartão (esforço M)
- **Design**: "10x de R$ X sem juros" nos cards, no produto e no carrinho, e seletor de parcelas no cartão.
- **Falta**: campo `installments` no pedido e no `PaymentRequest`, regra (até quantas vezes, valor mínimo da parcela, com ou sem juros), e exibição só onde fizer sentido.

### 7. Checkout sem login e carrinho de visitante ✅ feito (restam detalhes)
- **Feito**: o visitante monta a sacola e paga **sem conta**.
  - **Carrinho de visitante** no servidor (mesma tabela `carts`, sem usuário), identificado por um token aleatório de 32 bytes que o navegador guarda (`atelie.cart-token`) e envia em `X-Cart-Token`. O banco guarda só o **hash** (SHA-256). Preço, estoque e cupom continuam validados pelo servidor. Ao **entrar na conta**, o carrinho do visitante é **mesclado** ao da conta (quantidades limitadas ao estoque, produtos fora de venda são ignorados, cupom vem junto) e depois apagado.
  - **Pedido de visitante** (`orders.user_id` nulo, com nome e e-mail). Checkout em uma tela: seus dados, endereço digitado (não é salvo), frete por UF, cartão. Cada e-mail do pedido leva o **link de acompanhamento** `/pedido/<id>.<assinatura>`, assinado com HMAC (nada guardado no banco); por ele o visitante vê o pedido e pode cancelar. A confirmação mostra o link para copiar.
  - O admin vê o pedido com a marca "Visitante" (e a movimentação de estoque aparece como "visitante").
  - Limpeza diária dos carrinhos de visitante parados há mais de 30 dias (`app.guest.cart-retention-days`).
- **Falta**:
  - **Associar** pedidos de visitante a uma conta criada depois (hoje ficam separados, mesmo com o mesmo e-mail).
  - **Limite de requisições** (rate limit): qualquer pessoa pode criar carrinhos e disparar e-mails de pedido para um endereço qualquer. Em produção precisa de limite por IP e, de preferência, confirmação do e-mail.
  - Consultar um pedido de visitante por **e-mail + número** (para quem perdeu o e-mail).
  - Trocar o segredo dos links (`app.guest.order-link-secret`) invalida todos os links já enviados; não há rotação.
  - **Reserva de estoque**: a sacola não reserva nada, o estoque só é reservado ao pagar (igual a clientes com conta). Dois compradores podem ter o último item na sacola; quem pagar primeiro leva e o outro recebe a mensagem de estoque insuficiente.
  - CPF e celular (item 8).

### 8. Dados de identificação: CPF e celular (esforço P a M)
- **Design**: campos CPF e celular na etapa "Identificação".
- **Falta**: colunas no usuário (ou no pedido), validação de CPF (dígitos verificadores) e máscara. **Cuidado com LGPD**: guardar só o necessário.

### 9. Código de rastreio ✅ feito (versão manual)
- **Feito**: ao marcar um pedido como **Enviado**, o admin informa a transportadora e o código (e, se quiser, o link). O backend exige os dois, valida o formato (Correios: `AA123456789BR`; outras: 5 a 50 caracteres), aceita só link `http(s)` (nada de `javascript:`) e, para Correios sem link, usa o de rastreio dos Correios (`app.shipping.correios-tracking-url`). Dá para **corrigir** enquanto está "Enviado" (`PUT /api/admin/orders/{id}/tracking`). O cliente vê o cartão "Rastreamento" no pedido (conta ou link de visitante), com código copiável e link para a transportadora, e o e-mail de envio traz tudo isso.
- **Falta (integração real, ver a conversa sobre envio)**: peso e dimensões no produto, cotação de frete por API (agregador como Melhor Envio/Frenet, ou Correios com contrato) atrás de uma interface `ShippingProvider`, geração de etiqueta, e **rastreio automático** (webhook ou consulta) que leva o pedido sozinho a "Entregue". Também: e-mail ao corrigir o código (hoje a correção não avisa o cliente), e o link padrão dos Correios deve ser conferido no ambiente real.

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
