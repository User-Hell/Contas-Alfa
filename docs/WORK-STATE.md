# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum), retomada de `8afbec1`. |
| Checkpoint funcional aprovado | `3f2fe0d`, [CI 47574599012](https://github.com/User-Hell/Contas-Alfa/actions/runs/47574599012/attempts/2), compilação, unitários e 120/120 instrumentados. |
| Código em verificação | `2a6b8cb`, [CI 47609487399](https://github.com/User-Hell/Contas-Alfa/actions/runs/47609487399), terceira tentativa em execução. |
| Checkpoint da retomada | `8afbec1`, [CI 47456476762](https://github.com/User-Hell/Contas-Alfa/actions/runs/47456476762), 133 unitários e 116/116 instrumentados. |
| Persistência | Room 28, ZIP v2 e cenários v8. [Proveniência dos schemas](ROOM-SCHEMAS.md) |
| Workspace | A pasta inicial não tinha checkout Git nem patches recuperáveis dos módulos. Os commits foram registrados no repositório remoto. |

## Entregas

- **D12** — `b26af6a` adicionou ocupação por grupo, limpeza seletiva de temporários e redefinições de preferências, finanças e dados locais, com oferta de backup e recuperação da operação. O [CI 47569717643](https://github.com/User-Hell/Contas-Alfa/actions/runs/47569717643) verificou os três escopos, preservação do catálogo, restauração por ZIP e cache recente, com 118/118 instrumentados.
- **REV2** — `94084aa` consolidou tokens, filtros, barra inferior e folhas. Extrato `f262260`/`80679ec`, Home e Drawer `078699a`, Planejar `9f6d458` e primeira composição de Cartões `087bab5` reutilizam operações e valores do domínio. A geometria e as animações protegidas do arco foram preservadas. O [CI 47570999229](https://github.com/User-Hell/Contas-Alfa/actions/runs/47570999229) aprovou 118/118 no checkpoint da Home.
- **Cartões** — `2a6b8cb` reuniu composição, lançamentos, correção e acesso aos pagamentos da fatura em uma folha dedicada. O editor de cartão ganhou prévia ao vivo, seis cores e ajuste de matiz. A captura confirmou a hierarquia geral. A separação tonal entre os cards, as variações de dados e o aceite visual da folha permanecem abertos.
- **Evidência visual** — Extrato e início de Planejar comparados com M02/M04 em Android 320×640, mdpi, fonte 1,0. O topo da Home e as áreas inferiores dos quatro presets foram capturados em estado vazio. A carteira e a fatura foram comparadas com M03 com dados sintéticos. A captura de Planejar usa competência vazia. Os subfluxos e as variações de tema, tamanho, fonte e dados seguem na [matriz](G1-MATRIZ.md).
- **Falhas intermediárias** — Testes de baixa parcial, navegação para registros de Planejar e seleção do valor da fatura exigiram ajustes de interação ou de seleção semântica. Resultados, análises e capturas no [WORK-HISTORY](WORK-HISTORY.md).

## Próximas ações e portões

1. Concluir Cartões, inclusive percentual ideal informativo e marcador radial, composição dos subfluxos e comparação renderizada. Ampliar a comparação de Home, Drawer, Extrato e Planejar. Reconstruir os módulos restantes pelas composições detalhadas da REV2 e pelo pacote 93.
2. Manter as decisões pendentes de Fixos (transição de periodicidade com movimentos), Planejar (rateio) e Reserva (atribuição de pagamentos parciais às parcelas). Em D09, registrar a limitação de origem extraordinária e completar evidências de novos diagnósticos conforme a matriz.
3. Exercitar Compras §16.13, invariância oficial de D10, notificações com processo ausente, navegação Compose e backup SAF sob revogação ou interrupção. No PDF, conferir descrições extensas, paginação, valores grandes e reconciliação do recorte do Extrato.
4. Medir D09 em Room persistente, tela renderizada, carga fria e quente e consumo de memória. A medição existente usou Room em memória e excluiu renderização.

[Decisões e precedência](G1-AUTHORIZATION.md) · [Matriz G1](G1-MATRIZ.md) · [Compras §16.13](G1-COMPRAS-D07.md) · [WORK-HISTORY](WORK-HISTORY.md)
