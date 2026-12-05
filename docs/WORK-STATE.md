# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum), retomada de `8afbec1`. |
| Último checkpoint funcional aprovado | `b26af6a` · [CI 47569717643](https://github.com/User-Hell/Contas-Alfa/actions/runs/47569717643), compilação e unitários aprovados, 118/118 instrumentados. |
| Persistência | Room 28, ZIP 2 e cenários v8. [Proveniência dos schemas](ROOM-SCHEMAS.md) |
| Implementação visual | Tokens, navegação e fileira de filtros em `94084aa`. Extrato em `f262260`, com verificação renderizada pendente no [CI 47570365793](https://github.com/User-Hell/Contas-Alfa/actions/runs/47570365793). |

## Entrega e evidência

- D12 exibe espaço por grupo e limpa temporários antigos no cache. Redefinições de preferências, finanças e dados locais têm escopo explícito e oferecem backup. A operação usa o mecanismo recuperável da restauração. Os testes instrumentados cobrem preservação do catálogo, recomposição por ZIP e cache recente.
- A REV2 prioriza a composição detalhada no HTML sobre aproximações. Pacote 93 e decisões aprovadas regem os contratos. Preserve geometria e animações do arco, Kyu e assets protegidos.
- A fileira horizontal compartilhada foi aplicada às opções de tipo e categoria do Extrato, aos modos do Calendário e aos filtros de status e prioridade de Compras. A galeria de coleções mantém seus cards. O Extrato mantém um único acesso ao painel avançado, consulta e exportações do mesmo recorte.

## Pendências

1. Comparar as composições renderizadas com a referência e continuar pelos módulos inteiros. O aceite visual exige tema, tamanho e escala de fonte identificados. A captura do Preview `44c9edc` documenta divergências.
2. Fixos: transição de periodicidade com movimentos. Planejar: rateio entre categorias. Reserva: atribuição de pagamentos parciais da fatura a parcelas individuais. D09: origem extraordinária e critérios remanescentes de histórico e antecipação.
3. Manter abertas as validações de Compras §16.13, invariância de D10, notificações, navegação e backup SAF. Para PDF, conferir paginação, descrições extensas, valores grandes e reconciliação com o recorte. Para D09, medir base persistente, frio/quente, renderização e memória.

[Autorização e decisões](G1-AUTHORIZATION.md) · [Matriz G1](G1-MATRIZ.md) · [Compras §16.13](G1-COMPRAS-D07.md) · [WORK-HISTORY](WORK-HISTORY.md)
