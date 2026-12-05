# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum), retomada de `9ff6c7d`. |
| Último checkpoint verde | `078aa4d` · [CI 47444244855](https://github.com/User-Hell/Contas-Alfa/actions/runs/47444244855), 115/115 instrumentados. |
| Código do Calendário | `d35ff83` e `bfa127f`, com validação consolidada pendente. |
| Workspace | A pasta inicial não tinha checkout Git nem patches locais. O código está no remoto. |
| Persistência | Room 28, ZIP 2 e cenários v8. [Proveniência dos schemas](ROOM-SCHEMAS.md) |

## Entregas e evidência

- `d35ff83` registra saldo inicial assinado por competência e início, sem movimentar caixa. Na competência em curso combina a referência com o realizado sem reservas. Nas futuras usa a referência explícita. Adiciona filtros de cartão e estado na Agenda e de loja em Hábitos. Loja e categoria incidem sobre o mesmo produto.
- A [primeira tentativa do CI 47446238654](https://github.com/User-Hell/Contas-Alfa/actions/runs/47446238654/attempts/1) parou no descarte do Compose em `AppNavigationTest` (`runDetachLifecycle`). A [segunda tentativa](https://github.com/User-Hell/Contas-Alfa/actions/runs/47446238654/attempts/2) encontrou duas falhas de seleção de dia.
- `bfa127f` reúne os filtros no cabeçalho. O [CI 47448797559](https://github.com/User-Hell/Contas-Alfa/actions/runs/47448797559) aprovou compilação e unitários. Passaram os dois testes de seleção de dia e a restauração da referência e dos filtros. A suíte ficou em **115/116** pela visibilidade intermitente de “Ver lançamentos do mês” no teste de navegação do Histórico. A revisão automática de permissões expirou nas duas solicitações de reexecução. A causa da intermitência segue aberta.

## Próximas ações e pendências

1. Confirmar a suíte completa do Calendário. Depois concluir gestão de dados, caches e redefinições de D12.
2. Fixos: definir transição de âncora e periodicidade para séries com movimentos, inclusive pagamentos futuros. D09: falta uma fonte explícita para receitas extraordinárias, regra de antecipação e persistência da primeira evidência dos novos diagnósticos. Planejar conserva a edição por categoria até existir regra de rateio aprovada.
3. Exercitar Compras/§16.13 na interface e após recriação, invariância de D10 com Kyu, notificações e falha/reinício, navegação Compose e backup SAF com revogação ou interrupção. No PDF, conferir descrições extensas, paginação, valores grandes e recorte do Extrato.
4. Medir tela de Análises em base persistente, casos frio/quente e memória. O benchmark anterior usou Room em memória e excluiu renderização. Após os blocos funcionais, comparar as composições completas do pacote 93 com o Preview em dispositivo. O mantenedor identificou divergências em `44c9edc`. O aceite visual continua aberto.

[Decisões D01–D12](G1-AUTHORIZATION.md) · [Matriz G1](G1-MATRIZ.md) · [Compras §16.13](G1-COMPRAS-D07.md) · [Histórico de evidências](WORK-HISTORY.md)
