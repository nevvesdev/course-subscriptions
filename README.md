# Course Subscriptions

[![CI](https://github.com/nevvesdev/course-subscriptions/actions/workflows/ci.yml/badge.svg)](https://github.com/nevvesdev/course-subscriptions/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-6db33f)

API REST de uma plataforma de cursos por assinatura, com pagamentos via **Stripe (modo teste)**, webhooks verificados e idempotentes e testes automatizados.

## O problema que este projeto resolve

Integrar um sistema de pagamento é fácil quando tudo funciona. O difícil é quando algo falha:

| Cenário | Como o projeto trata |
|---|---|
| O usuário paga e fecha o navegador | O acesso é liberado somente pelo webhook, nunca pelo redirecionamento |
| Alguém forja uma notificação de pagamento | A assinatura `Stripe-Signature` é verificada sobre o corpo bruto |
| O Stripe reenvia o mesmo evento | O ID do evento é gravado na mesma transação da alteração |
| Duas cópias do evento chegam ao mesmo tempo | A chave primária garante um único processamento |
| Os eventos chegam fora de ordem | O estado atual é consultado no Stripe; o evento é só um aviso |
| Clique duplo no checkout | O checkout aberto é reaproveitado e há `Idempotency-Key` |
| O Stripe está fora do ar | A API responde erro e o evento não é marcado como processado |
| O Stripe demora a responder | Timeouts e até 2 novas tentativas de rede |
| O webhook nunca chega | Reconciliação periódica compara o estado local com o do Stripe |
| Eventos diferentes disputam a mesma assinatura | Bloqueio otimista, com releitura e nova consulta |

O domínio (planos e aulas) é propositalmente simples. O foco é a camada de cobrança.

## Como funciona

```mermaid
sequenceDiagram
    participant U as Usuário
    participant A as API
    participant S as Stripe
    U->>A: POST /subscriptions/checkout
    A->>S: cria Checkout Session
    A-->>U: checkoutUrl (assinatura INCOMPLETE)
    U->>S: paga
    S->>A: webhook assinado
    A->>A: verifica a assinatura
    A->>S: consulta o estado atual
    A->>A: registra o evento e atualiza (mesma transação)
    U->>A: GET /content/lessons
    A-->>U: 200 se a assinatura estiver ACTIVE
```

Eventos tratados: `checkout.session.completed`, `customer.subscription.created`, `customer.subscription.updated`, `customer.subscription.deleted`, `invoice.paid` e `invoice.payment_failed`.

Além do webhook, um job consulta o Stripe a cada 15 minutos (configurável) para corrigir assinaturas cujo evento se perdeu.

Estados da assinatura: `INCOMPLETE`, `ACTIVE`, `PAST_DUE` e `CANCELED`. Só `ACTIVE` libera o conteúdo, e `CANCELED` é um estado final.

## Stack

- Java 21 e Spring Boot 4.2.0 (Maven)
- PostgreSQL 17 e Flyway
- Spring Security com JWT (Resource Server) e BCrypt
- Stripe Java SDK e Stripe CLI
- JUnit, Mockito, MockMvc e Testcontainers
- springdoc-openapi (Swagger UI)
- Docker, Docker Compose e GitHub Actions

## Arquitetura

Monólito em camadas, com os módulos `identity`, `catalog`, `billing` e `content`:

```
br.com.nevvesdev.coursesubs
├── config            # beans, propriedades e segurança
├── controller        # camada HTTP
├── service           # casos de uso
├── domain            # entidades, regras, repositórios e portas
├── infrastructure    # Stripe e emissão de JWT
└── exception         # erros de negócio e ProblemDetail
```

O Stripe fica atrás de interfaces definidas no domínio (`PaymentGateway` e `WebhookVerifier`), o que permite testar sem acessar a internet.

### Decisões registradas

- [ADR 0001: arquitetura em camadas](docs/adr/0001-arquitetura-em-camadas.md)
- [ADR 0002: liberação de acesso somente via webhook](docs/adr/0002-liberacao-de-acesso-somente-via-webhook.md)
- [ADR 0003: Testcontainers em vez de H2](docs/adr/0003-testcontainers-em-vez-de-h2.md)
- [ADR 0004: autenticação JWT stateless](docs/adr/0004-autenticacao-jwt-stateless.md)
- [ADR 0005: checkout sem duplicidade](docs/adr/0005-checkout-sem-duplicidade.md)
- [ADR 0006: webhooks idempotentes](docs/adr/0006-webhooks-idempotentes.md)
- [ADR 0007: reconciliação periódica](docs/adr/0007-reconciliacao-periodica.md)

## Como executar

### Pré-requisitos

- Docker e `docker-compose`
- JDK 21 (apenas para rodar fora do Docker ou executar os testes)
- Conta no Stripe (sandbox) e [Stripe CLI](https://docs.stripe.com/stripe-cli/install)

### 1. Preparar o Stripe

Na sandbox, crie um produto com dois preços recorrentes em BRL (mensal e anual), com os mesmos valores retornados por `GET /api/v1/plans`. Copie os IDs que começam com `price_` e a chave secreta `sk_test_`.

### 2. Configurar as variáveis

```bash
cp .env.example .env
```

| Variável | Descrição |
|---|---|
| `JWT_SECRET` | segredo próprio com pelo menos 32 caracteres (`openssl rand -base64 48`) |
| `STRIPE_SECRET_KEY` | chave de teste (`sk_test_...`); chaves de produção são recusadas |
| `STRIPE_WEBHOOK_SECRET` | exibido pelo `stripe listen` (`whsec_...`) |
| `STRIPE_PRICE_MONTHLY` | ID do preço mensal |
| `STRIPE_PRICE_ANNUAL` | ID do preço anual |
| `APP_RECONCILIATION_INTERVAL` | opcional; intervalo da reconciliação (padrão `PT15M`) |
| `DB_HOST`, `DB_PORT` | opcionais; padrão `localhost:5432` |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | opcionais; padrões de desenvolvimento |

Nunca versione o `.env`.

### 3. Encaminhar os webhooks

Em um terminal separado, na raiz do projeto:

```bash
stripe listen --api-key "$(grep '^STRIPE_SECRET_KEY=' .env | cut -d= -f2)" \
  --events checkout.session.completed,customer.subscription.created,customer.subscription.updated,customer.subscription.deleted,invoice.paid,invoice.payment_failed \
  --forward-to localhost:8080/api/v1/webhooks/stripe
```

Copie o `whsec_` exibido para o `.env`.

### 4. Subir o banco e a aplicação

**Opção A: tudo no Docker** (não precisa de JDK)

```bash
docker-compose down
docker-compose up -d --build
```

**Opção B: desenvolvimento** (banco no Docker, aplicação local com JDK 21)

```bash
docker-compose up -d postgres
./mvnw spring-boot:run
```

- Swagger UI: http://localhost:8080/swagger-ui.html (use **Authorize** com o `accessToken`)
- Saúde: http://localhost:8080/actuator/health

## Endpoints

| Método | Rota | Autenticação | Descrição |
|---|---|---|---|
| POST | `/api/v1/auth/register` | não | cria a conta |
| POST | `/api/v1/auth/login` | não | devolve o token (1 hora) |
| GET | `/api/v1/users/me` | Bearer | dados do usuário logado |
| GET | `/api/v1/plans` | não | planos disponíveis |
| POST | `/api/v1/subscriptions/checkout` | Bearer | inicia o pagamento |
| GET | `/api/v1/subscriptions/me` | Bearer | situação da assinatura |
| GET | `/api/v1/content/lessons` | Bearer | aulas, só para assinantes ativos |
| POST | `/api/v1/webhooks/stripe` | assinatura do Stripe | recebe os eventos |
| GET | `/api/v1/checkout/success` e `/cancel` | não | retorno informativo, não altera nada |

## Demonstração do fluxo

1. Cadastre-se:

```json
POST /api/v1/auth/register
{ "name": "Maria", "email": "maria@exemplo.com", "password": "senha-segura-123" }
```

2. Faça login em `POST /api/v1/auth/login` com o mesmo e-mail e senha e use o `accessToken` como Bearer Token.
3. `GET /api/v1/content/lessons` responde **403**.
4. Inicie o checkout:

```json
POST /api/v1/subscriptions/checkout
{ "planCode": "MONTHLY" }
```

5. Abra a `checkoutUrl` e pague com o cartão de teste `4242 4242 4242 4242`, validade futura e qualquer CVC.
6. `GET /api/v1/subscriptions/me` mostra **ACTIVE** e `GET /api/v1/content/lessons` responde **200**.
7. Cancele a assinatura no painel do Stripe: o acesso volta a responder **403**.

### Simulando um webhook perdido

1. Defina `APP_RECONCILIATION_INTERVAL=PT1M` no `.env` e reinicie a aplicação.
2. Pare o `stripe listen`, faça um checkout com um usuário novo e pague.
3. A assinatura fica `INCOMPLETE` e, em cerca de 1 minuto, passa a `ACTIVE`.

## Como executar os testes

Requer Docker em execução. Não precisa de conta no Stripe nem de `.env`.

```bash
./mvnw verify
```

São **35 testes**. Os de integração rodam contra um PostgreSQL real (Testcontainers), com as migrations do Flyway.

| Classe | O que verifica |
|---|---|
| `WebhookIntegrationTest` | pagamento aprovado e recusado, cancelamento, duplicatas (inclusive simultâneas), eventos fora de ordem, disputa entre eventos diferentes, assinatura inválida e falha do Stripe |
| `ReconciliationIntegrationTest` | webhook de pagamento ou cancelamento perdido, checkout não pago e falha isolada |
| `SubscriptionIntegrationTest` | checkout, clique duplo, troca de plano e página de sucesso sem efeito |
| `StripePaymentGatewayTest` | criação do checkout contra um servidor HTTP local |
| `OpenApiIntegrationTest` | documentação da API publicada |
| `AuthIntegrationTest` | cadastro, login e rotas protegidas |
| `PlanIntegrationTest` | listagem de planos |
| `PersistenciaIntegrationTest` e `CourseSubscriptionsApplicationTests` | banco, migrations e subida da aplicação |

## Roadmap

- [x] **Fase 0:** scaffold, ADRs iniciais, camadas e CI
- [x] **Fase 1:** Docker Compose, PostgreSQL, Flyway e Testcontainers
- [x] **Fase 2:** cadastro, login com JWT e catálogo de planos
- [x] **Fase 3:** Checkout Session e assinatura pendente
- [x] **Fase 4:** webhooks verificados e idempotentes e conteúdo protegido
- [x] **Fase 5:** resiliência (timeouts, reconciliação e disputas)
- [x] **Fase 6:** Swagger UI, aplicação no Docker Compose e demonstração

## Limitações conhecidas

- O webhook é processado de forma síncrona, sem fila. Em caso de falha, a recuperação depende do reenvio pelo Stripe.
- A reconciliação consulta as assinaturas uma a uma, sem paginação, e pode atrasar até um intervalo.
- Com várias instâncias, todas executariam a reconciliação (não há lock distribuído).
- Um pagamento atrasado (`PAST_DUE`) bloqueia o acesso imediatamente, sem período de tolerância.
- Cancelamento e troca de plano de uma assinatura ativa não são feitos pela API.
- As aulas são uma lista fixa no código.
- Sem logout, revogação de token, refresh token ou limite de tentativas de login.
- O cadastro informa quando um e-mail já existe.
- O teste do adaptador do Stripe cobre apenas a criação do checkout.
- Sem frontend; a interação é pelo Swagger UI ou por um cliente HTTP.
- O Swagger UI é público; em produção deveria ser restrito ou desativado.
- Sem implantação em ambiente de nuvem.
- Apenas Stripe em modo teste: nenhum dinheiro real é movimentado.

## Desenvolvido por

João Victor · [GitHub](https://github.com/nevvesdev) · [LinkedIn](https://www.linkedin.com/in/nevvesdev/)

## Licença

Distribuído sob a licença MIT. Veja o arquivo [LICENSE](LICENSE).