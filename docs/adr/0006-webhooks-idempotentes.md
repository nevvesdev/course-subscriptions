# ADR 0006: Webhooks idempotentes e independentes de ordem

- **Status:** Aceito

## Contexto

O Stripe pode reenviar um evento e não garante a ordem de entrega.

## Decisão

- Verificar a assinatura sobre o corpo bruto.
- Usar o evento só como aviso e consultar o estado atual no Stripe.
- Gravar o ID do evento na mesma transação da alteração (chave primária).
- Copiar valores absolutos, sem nunca somar prazo.
- Cancelamento é um estado final.

## Consequências

- Uma chamada ao Stripe por evento novo.
- Processamento síncrono: em caso de falha, respondemos erro e dependemos do reenvio.