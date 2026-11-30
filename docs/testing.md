# Testes do backend

Dois níveis, separados pelo nome da classe e pela fase do Maven:

| Nível | Classes | Comando | Precisa de Docker? | Tempo |
|---|---|---|---|---|
| **Unitários** | `*Test` | `./mvnw test` | Não | alguns segundos |
| **Integração** | `*IT` | `./mvnw verify` (roda os dois) | **Sim** | cerca de 25 s |

Rodar só uma classe de integração, pulando os unitários:

```bash
./mvnw verify -Dtest=NoSuchTest -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=ConcurrencyIT
```

Sem Docker, os testes de integração são **ignorados** (não falham), então `verify` continua utilizável em qualquer máquina.

## Como a integração funciona

- Cada teste sobe a **aplicação inteira** (`@SpringBootTest` + MockMvc) contra um **PostgreSQL 16 real em contêiner** (Testcontainers), a mesma imagem do `docker-compose.yml`. O contêiner sobe uma vez e é compartilhado por todas as classes.
- O Flyway constrói o banco **do zero** a cada execução. Por isso a suíte também prova que as migrações V1 a V14 funcionam num banco vazio, e o Hibernate valida o mapeamento contra o esquema real.
- **O banco de desenvolvimento nunca é tocado.** Nenhum teste usa `localhost:5432`.
- Nada sai da máquina: o envio de e-mail (`EmailService`) e a consulta de CEP (`CepClient`) são substituídos por mocks, e as fotos vão para uma pasta temporária.
- Como o banco é compartilhado, cada teste cria os próprios dados com nomes únicos (`Fixtures`) e, quando precisa de totais (painel de resumo), compara **diferenças** (antes e depois), nunca valores absolutos.

Ajudantes em `src/test/java/.../it/`:

- `AbstractIT`: base de todos os testes (contêiner, mocks, propriedades).
- `Api`: chamadas HTTP curtas (`get`, `post`, `upload`...) e leitura de JSON com JsonPath.
- `Fixtures`: cria produto, cliente, endereço e compra.
- `Parallel`: dispara tarefas **no mesmo instante** em várias threads, para provocar corridas.

## O que cada classe cobre

| Classe | Cobre |
|---|---|
| `ApplicationContextIT` | migrações do zero, administrador e cupons de exemplo |
| `AuthIT` | cadastro, login, senha em hash, e-mail duplicado, token adulterado, recuperação de senha de uso único |
| `AdminAccessIT` | área de admin fechada para visitante e cliente; o papel é lido do banco a cada requisição |
| `CatalogAndStockIT` | SKU, produto inativo, **ledger de estoque sempre igual ao saldo**, estoque nunca negativo |
| `GuestCartIT` | carrinho de visitante, token só em hash, limite de itens, mesclagem ao entrar, **corridas** de criação e mesclagem |
| `OrderFlowIT` | pedido (conta e visitante), cartão recusado sem efeito, cancelamento devolve estoque e cupom, máquina de estados, rastreio, e-mails, link assinado |
| `ConcurrencyIT` | **último item vendido para um só**, cupom de uso único, cancelamento em duplicidade, avanço de status simultâneo |
| `PromotionsIT` | preço promocional ao vivo, maior desconto vence, cupom empilha, pedido congela os preços, `expectedTotal` |
| `CouponAdminIT` | regras do CRUD, código imutável, exclusão só sem uso, edição não apaga o contador de usos |
| `PhotosIT` | upload validado pelo conteúdo, limites, ordem, exclusão com o arquivo, chaves maliciosas |
| `PaymentsIT` | **pagamento assíncrono**: pedido que espera e reserva estoque, webhook assinado, repetição (também simultânea), assinatura forjada, falha de cartão, expiração, pagamento tardio estornado, pagamento × prazo no mesmo instante |
| `RateLimitIT` | **limite de tentativas**: conta travada mesmo para a senha certa, sucesso zera as falhas, *password spraying*, cadastro, reset por endereço e por e-mail (sem revelar quem tem conta), compra de visitante, o limite desligável |
| `DashboardIT` | vendas por período, comparação, série diária, pendências, estoque baixo |
| `GuestCartCleanupIT` | limpeza de carrinhos de visitante abandonados |

## Os testes realmente protegem?

Um teste que nunca falha não prova nada. Os de concorrência foram conferidos com **mutação**: quebrei o código de propósito e verifiquei que o teste falha.

- Removi a condição atômica de limite de usos do cupom (`CouponRepository.consumeUse`): `ConcurrencyIT` falhou.
- Removi o bloqueio de linha dos pedidos (`@Lock` em `OrderRepository`): os testes de cancelamento duplicado e de avanço simultâneo falharam.
- Limite de tentativas (ver [`security.md`](security.md)): sem a checagem do bloqueio no login, sem o registro das falhas e sem o limite por caixa de entrada, o `RateLimitIT` falhou.
- Pagamentos (ver [`payments.md`](payments.md)): sem o registro de idempotência do webhook, sem a trava de linha no job de expiração, sem a conferência da assinatura e sem o estorno do pagamento tardio, o `PaymentsIT` falhou em todos os casos.

Para repetir a verificação, altere a linha, rode a classe e restaure com `git checkout -- <arquivo>`.

## O que a suíte não cobre

- **Limite de tamanho do upload** (5 MB): é configuração do servidor web, e o MockMvc não passa por ele. Conferi à mão.
- **Navegador e frontend:** não há testes automatizados de interface; o frontend é verificado por `tsc`, `eslint` e teste manual.
- **ViaCEP e envio de e-mail reais:** substituídos por mocks.
- **Concorrência entre várias instâncias do app:** os testes usam uma instância e várias threads. As garantias vêm do banco (`UPDATE` atômico, `SELECT ... FOR UPDATE`, restrições únicas), então valem também com várias instâncias, mas isso não foi exercitado.
