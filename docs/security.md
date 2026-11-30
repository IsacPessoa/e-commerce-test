# Segurança

O que o projeto faz para não ser fácil de abusar, **por que** e onde estão os limites. Nada aqui substitui uma revisão antes de
receber dinheiro de verdade; é o conjunto básico que um serviço público precisa ter.

## 1. Segredos fora do código

Nenhum segredo fica no `application.yml`. A configuração tem dois perfis:

| Perfil | Quando | Segredos |
|---|---|---|
| `dev` (padrão) | notebook, Docker de demonstração, CI, testes | valores óbvios em `application-dev.yml` (contêm `dev-only`, ou são o `admin12345` da demonstração) |
| `prod` | qualquer coisa exposta | **variáveis de ambiente obrigatórias**, sem valor padrão |

Em `prod` o `SecretsGuard` **impede a aplicação de iniciar** se um segredo estiver ausente, fraco ou ainda for um valor de
desenvolvimento, e a mensagem diz qual variável corrigir. É melhor falhar na subida do que rodar com uma senha adivinhável.

| Variável | Regra em `prod` |
|---|---|
| `JWT_SECRET` | Base64 de pelo menos 32 bytes: `openssl rand -base64 32` |
| `ORDER_LINK_SECRET` | pelo menos 32 caracteres (assina os links de pedido de visitante) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | senha com pelo menos 12 caracteres e diferente da padrão |
| `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` | senha diferente da de desenvolvimento |
| `FRONTEND_URL` | endereço público da loja (vai nos e-mails) |
| `MAIL_HOST` (+ `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`) | SMTP real, com STARTTLS |
| `CLIENT_IP_HEADER` | ver a seção 2 |

Ativar: `SPRING_PROFILES_ACTIVE=prod`. Em `dev` a aplicação grava um **aviso** na subida lembrando que os segredos são de desenvolvimento.

> **Limite honesto:** o repositório é público e o JWT de desenvolvimento está nele. Isso é proposital (é uma chave inútil fora do seu
> notebook), mas significa que **uma instância exposta sem `prod` é uma instância insegura**. O `SecretsGuard` existe para que
> esquecer isso não seja silencioso em produção, não para proteger o perfil `dev`.

## 2. Limite de tentativas

Em memória, janela deslizante (`RateLimiter`), chamado pelos controladores antes de fazer o trabalho. Passou do limite: **429** com o
cabeçalho `Retry-After`, e o frontend mostra "tente novamente em N minutos".

| Ação | Limite | Por quê |
|---|---|---|
| Login errado | 5 por conta e endereço / 15 min | força bruta de senha |
| Login errado | 30 por endereço / 15 min | testar uma senha comum em muitas contas (*password spraying*) |
| Cadastro | 10 por endereço / hora | criação em massa de contas |
| Esqueci a senha | 5 por endereço, **3 por e-mail** / hora | encher a caixa de entrada de alguém |
| Redefinir senha | 10 por endereço / hora | adivinhar o token |
| Pedido de visitante | 20 por endereço, **5 por e-mail** / hora | usar a loja para spam e reservar estoque |
| Sacola de visitante | 100 por endereço / 10 min | encher a tabela de carrinhos |

Detalhes que importam:

- **Só as falhas de login contam.** Quem digita certo nunca é atrasado, e um login com sucesso zera a contagem daquela conta. Enquanto a
  conta está travada, **até a senha certa é recusada**: senão o travamento não impediria a tentativa número 6.
- **A resposta não revela quem tem conta.** "Esqueci a senha" conta a chamada exista o e-mail ou não e responde igual; o login devolve a
  mesma mensagem e **gasta o mesmo tempo** para e-mail desconhecido (faz um BCrypt de mentira), então nem o cronômetro entrega.
- **O endereço do cliente só vem de um cabeçalho se você disser que ele é confiável** (`app.security.client-ip-header`). Atrás do nosso
  nginx é o `X-Real-IP`, que o nginx sobrescreve. Sem isso, qualquer um escolheria o endereço pelo qual é contado. Para listas
  (`X-Forwarded-For`) vale a **última** entrada, a que o proxy mais próximo acrescentou.
- **Limites configuráveis** em `app.security.rate-limit.*`; `enabled=false` serve só para experimentar localmente.

> **Limite honesto:** os contadores vivem na memória de **uma** instância. Com várias réplicas cada uma conta sozinha e o limite real
> fica N vezes maior; o conserto é um armazenamento compartilhado (Redis). O número de chaves é limitado e uma limpeza periódica
> remove as expiradas.

## 3. Cabeçalhos e política de conteúdo

O nginx do frontend envia, em **todas** as respostas (inclusive `/assets`, onde um `add_header` próprio faria o nginx descartar os do
servidor, por isso o arquivo `security-headers.conf` é incluído em cada `location`):

- `Content-Security-Policy`: scripts só do próprio site e de `js.stripe.com`; quadros só da Stripe; `object-src 'none'`;
  `frame-ancestors 'none'`; `form-action 'self'`. Se alguém conseguisse injetar HTML, o navegador se recusaria a rodar um script de
  outro lugar. `style-src` aceita `'unsafe-inline'` porque o React usa atributos `style` (as bolinhas de cor).
- `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`, e `server_tokens off`.

A API recebe os cabeçalhos do Spring Security (sem duplicar). `Strict-Transport-Security` fica para quem termina o HTTPS (o deploy).

**Verificado num nginx real:** o fluxo de cartão com o campo da Stripe carregado, sem nenhuma violação de política.

## 4. O que já existia e continua valendo

- Senhas com **BCrypt**; o papel do usuário é lido **do banco a cada requisição**, não do token (rebaixar um admin vale na hora).
- O número do cartão **nunca passa pelo servidor** com a Stripe, e a `toString` do pedido de pagamento mascara os dados do cartão.
- Webhook do provedor com **assinatura** e proteção contra repetição (ver `docs/payments.md`).
- Upload de foto validado pelo **conteúdo**; links de pedido de visitante assinados com HMAC e sem nada guardado.
- Erros nunca devolvem *stack trace*; a área `/api/admin/**` exige o papel ADMIN no servidor, não só na interface.

## 5. Dependências

- **Dependabot** (`.github/dependabot.yml`) abre PRs semanais para Maven, npm, Docker e GitHub Actions.
- `npm audit` zerado (era 13 vulnerabilidades, todas em ferramentas de desenvolvimento como o Vite).

## 6. O que fica de fora (de propósito)

- **Confirmação de e-mail na compra de visitante.** Exigir um código por e-mail antes de pagar tira a compra sem cadastro que a loja
  quer oferecer. O abuso que ela evitaria (usar a loja para mandar e-mail a um terceiro, reservar estoque) já é contido pelos limites
  por endereço e **por e-mail**, e um pedido sem pagamento expira em 30 minutos. Se o abuso aparecer, o código por e-mail é a evolução.
- Autenticação em dois fatores, bloqueio permanente de conta e CAPTCHA.
- Renovação (*refresh*) e revogação de JWT: o token dura 1 hora e não há "sair em todos os dispositivos".
- WAF, detecção de anomalias e auditoria de acesso do admin.

## Checklist para publicar

- [ ] `SPRING_PROFILES_ACTIVE=prod` e todas as variáveis da tabela da seção 1
- [ ] HTTPS na frente de tudo (e `Strict-Transport-Security` na borda)
- [ ] `CLIENT_IP_HEADER` apontando para o cabeçalho que **o seu** proxy escreve
- [ ] chaves da Stripe de produção só no gerenciador de segredos da plataforma, nunca no repositório
- [ ] `DEMO_DATA=false` (padrão em `prod`) e nenhuma conta de demonstração
- [ ] backup do PostgreSQL e logs sem dados de cartão nem tokens
