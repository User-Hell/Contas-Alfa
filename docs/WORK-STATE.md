# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum) |
| Checkpoint funcional | `b6aeaf1`. Base desta retomada `44c9edc`. |
| Workspace | Pasta de trabalho inspecionada sem checkout Git nem patches locais de código. |
| Fase | G1, bloco de Fixos. Aceite integral dos 14 módulos em aberto. [Publicação vigente](PROGRESSO.md) |

## Fixos e persistência

- Semanal e quinzenal com data âncora explícita e ocorrência identificada pela série e pela data prevista. Mantêm a chave civil persistida e agrupam a previsão pela competência configurada. Pagamentos na mesma data em duas cobranças continuam distintos. Os modelos mensais e seus identificadores foram preservados.
- Valor variável exige valor efetivo na baixa. Reajustes futuros têm início explícito e a diferença de uma quitação não altera a previsão seguinte. Cadastro e edição oferecem observação, ícone e cor. As observações de movimentos seguem associadas ao pagamento. Assinaturas de 7/14 dias usam equivalentes estimados de 52/26 cobranças por ano, com vencimentos calculados pelo calendário real.
- Room 2.8.4 no esquema 27, com as exportações 9–27. Colunas novas são opcionais na migração 26→27. Manifesto ZIP formato 2 e cenários v7. A restauração valida a identidade das ocorrências datadas e aceita backups anteriores. [Proveniência Room](ROOM-SCHEMAS.md)

## Validação

- [CI consolidado 47411581479](https://github.com/User-Hell/Contas-Alfa/actions/runs/47411581479) em `b6aeaf1`: compilação debug e androidTest, 129 unitários aprovados e **111/111 instrumentados**.
- [CI dirigido 47409980076](https://github.com/User-Hell/Contas-Alfa/actions/runs/47409980076): 47/47 instrumentados nos conjuntos de migração, pagamentos e backup. A compilação inicial em [47408929064](https://github.com/User-Hell/Contas-Alfa/actions/runs/47408929064) encontrou uma declaração duplicada na validação ZIP e a chamada de Cartões com a assinatura antiga do editor. Corrigidas antes de consolidar o código.

## Pendências e ordem de retomada

1. Fixos: falta a regra de troca de âncora ou periodicidade de séries já movimentadas, especialmente com cobranças futuras já pagas. A implementação conserva o calendário cadastrado e oferece ajuste de valor por ocorrência ou por vigência. A edição direta de calendário fica em aberto até definir a transição entre as regras e o destino dos movimentos futuros. Conferir formulários, filtros integrados e lembretes por ocorrência em dispositivo.
2. Reserva: fontes parceladas, deduplicação com médias de categoria, término e histórico de custo e cobertura. Em seguida, D10, integração Planejar/Limites, D09, Calendário e D12, nessa ordem. [Matriz vigente](G1-MATRIZ.md)
3. Continuam abertas a correção de Compras pela interface e após recriação, a invariância de D10 sobre Kyu, notificações e falhas/reinício, a navegação Compose e o backup SAF com revogação ou interrupção. [Histórico de evidências](WORK-HISTORY.md) e [Compras §16.13](G1-COMPRAS-D07.md)
4. Desempenho de Análises ainda requer base persistente, consultas frias e aquecidas, renderização e memória. O benchmark anterior usou Room em memória, sem renderização. No PDF faltam descrições extensas, paginação em cenários extremos, valores grandes e reconciliação com o recorte na interface. A consolidação visual do pacote 93 vem depois das funcionalidades.

A [autorização G1](G1-AUTHORIZATION.md) reúne D01–D12 e a precedência do pacote 93. O estado anterior está no [WORK-HISTORY](WORK-HISTORY.md).
