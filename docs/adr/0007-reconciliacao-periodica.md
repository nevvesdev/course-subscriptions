# ADR 0007: Reconciliação periódica com o Stripe

- **Status:** Aceito

## Contexto

O webhook é o caminho principal, mas pode nunca chegar (aplicação fora do ar por muito
tempo, endpoint mal configurado).

## Decisão

- A cada 15 minutos (configurável), consultar no Stripe as assinaturas não canceladas.
- Reusar a mesma regra de sincronização dos webhooks.
- Uma falha em um registro não interrompe os demais.

## Consequências

- O estado se corrige sozinho, com atraso de até um intervalo.
- Uma ou duas chamadas por assinatura a cada execução: não escala sem paginação e lotes.
- Com várias instâncias, todas executariam o job; seria preciso um lock distribuído.