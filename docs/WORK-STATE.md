# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum) |
| Checkpoint funcional | `6336fbf`. Base desta retomada `2e3813f`. |
| Workspace | Pasta de trabalho sem checkout Git. Nenhum patch local não consolidado encontrado nessa pasta. A branch foi atualizada com verificação do HEAD remoto. |
| Fase | G1 em andamento. Aceite integral dos 14 módulos permanece aberto. Publicação vigente em [Progresso](PROGRESSO.md). |

## Persistência

- Room 2.8.4, esquema 26, sem alteração nesta retomada. As exportações 9–26 estão versionadas. [Proveniência Room](ROOM-SCHEMAS.md)
- O manifesto ZIP continua no formato 2. O payload dos cenários passa a v7, com leitura de v1–v7 e registro das ocorrências de uma hipótese por vigência. O formato de sensibilidade de Análises lê a representação anterior. As exportações CSV e PDF usam o recorte do Extrato. O relatório técnico TXT contém apenas o status local, sem dados de lançamentos.

## Entregas validadas

| Área | Commits | Entrega |
|---|---|---|
| D10 | `3e46e65`, `601b05c`, `f70091a` | Vigência sobre ocorrências da referência congelada e hipóteses para limites do dia a dia e economia planejada. O teste de invariância inclui projeção, orçamento, razão, limiares e registros do fixture. |
| Compras / §16.13 | `601b05c` | O ajuste de fatura ativo protege o estorno. Depois de removê-lo, o checkout pode ser estornado se não houver pagamentos ou ajustes ativos. |
| Fixos | `9dfc3e6`, `6336fbf` | Reajuste em competência futura selecionável, com autorização pelo início financeiro e preservação das previsões anteriores. |
| D09 e Calendário | `a49935d`, `f70091a` | Sensibilidade de déficit/recuperação e erosão de margem configurável. Atalhos entre Análises e Hábitos compartilham competência. |
| D12 | `ea9dfb8`, `a49935d`, `01427be` | PDF paginado do recorte atual, diagnóstico local exportável e limpeza seletiva de prévias antigas. |

## Validação e riscos

- [CI 47404463706](https://github.com/User-Hell/Contas-Alfa/actions/runs/47404463706), `6336fbf`: compilação debug e androidTest aprovadas, 129 unitários aprovados nos logs e **108/108 instrumentados**. O checkpoint financeiro [47401999373](https://github.com/User-Hell/Contas-Alfa/actions/runs/47401999373) passou com 105/105. O checkpoint de sensibilidade e PDF [47402777109](https://github.com/User-Hell/Contas-Alfa/actions/runs/47402777109) passou com 106/106.
- Os CIs [47402333575](https://github.com/User-Hell/Contas-Alfa/actions/runs/47402333575) e [47403172449](https://github.com/User-Hell/Contas-Alfa/actions/runs/47403172449) encontraram falhas de compilação distintas. O PDF fechava `PdfDocument` com uma API Kotlin incompatível, corrigida em `a49935d`. O teste de Fixos chamava a sobrecarga sem retorno de ID, corrigida em `6336fbf`. O mesmo erro de Fixos reapareceu nos CIs dos commits intermediários, anteriores à correção.

- A validação Android permanece aberta para intermitência Compose/`SnapshotStateObserver`, entrega de notificações com processo recriado ou ausente e backup com permissão SAF revogada ou interrupção. Os sintomas e CIs anteriores estão no [WORK-HISTORY](WORK-HISTORY.md).
- O benchmark D09 existente usa Room em memória e exclui renderização. Medir tela completa, base persistente, consultas frias e quentes e memória antes do aceite.
- A invariância exercitada em D10 cobre o estado e os indicadores do fixture. Seguem abertos arco/humor do Kyu, entrega de notificações e as combinações de reinício e falha previstas em §17.5.1.

## Próximas ações

1. Completar fontes individuais de Metas, a participação explícita da Reserva e o corredor de cenários em D10. Exercitar correção financeira de Compras pela interface e durante recriação.
2. Fechar recorrências semanais/quinzenais e editores de Fixos, origem parcelada e histórico de custos da Reserva e integração de Planejar com Limites.
3. Completar diagnósticos restantes de D09, saldo de referência e filtros de Hábitos no Calendário. Validar navegação entre as telas.
4. Concluir gestão de dados por escopo, validar exportações, SAF e recuperação. Depois, executar consolidação visual e acessibilidade do pacote 93, instalação limpa e atualização assinada sobre a release anterior.

A [autorização G1](G1-AUTHORIZATION.md), a [matriz vigente](G1-MATRIZ.md) e a [matriz de Compras](G1-COMPRAS-D07.md) mantêm os critérios aprovados. O estado operacional anterior foi arquivado no [WORK-HISTORY](WORK-HISTORY.md).
