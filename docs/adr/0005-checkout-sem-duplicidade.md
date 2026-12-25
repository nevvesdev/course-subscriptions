# ADR 0005: Checkout sem duplicidade

- **Status:** Aceito

## Contexto

Clique duplo, requisições simultâneas ou uma resposta perdida podem gerar dois checkouts e,
no pior caso, duas cobranças para o mesmo usuário.

## Decisão

- Índice único parcial: no máximo uma assinatura não cancelada por usuário.
- Um checkout ainda aberto é reaproveitado; ao trocar de plano, o anterior é expirado.
- Chamadas de criação levam `Idempotency-Key` determinística.
- Bloqueio otimista (`version`) contra alterações concorrentes.
- Nenhuma transação de banco fica aberta durante a chamada ao Stripe.

## Consequências

- Em uma disputa entre requisições, uma delas recebe 409 e deve tentar de novo.
- Cada nova tentativa consulta o Stripe antes de criar outra sessão.