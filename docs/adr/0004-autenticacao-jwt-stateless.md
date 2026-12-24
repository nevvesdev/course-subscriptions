# ADR 0004: Autenticação JWT stateless com o Resource Server do Spring Security

- **Status:** Aceito

## Contexto

A API precisa identificar o assinante, mas autenticação não é o foco do projeto.

## Decisão

- JWT assinado com HS256, validade de 1 hora, segredo vindo de `JWT_SECRET` (sem valor padrão).
- Validação pelo suporte nativo do Spring Security, sem filtro JWT escrito à mão.
- Senhas com BCrypt.

## Alternativas consideradas

- **Filtro próprio com biblioteca externa:** mais código sensível para manter.
- **RS256:** indicado quando outros serviços validam o token, o que não é o caso aqui.

## Consequências

- Não há logout nem revogação antes de o token expirar.
- Sem refresh token: após 1 hora é preciso fazer login de novo.