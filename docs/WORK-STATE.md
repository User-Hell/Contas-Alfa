# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch de implementação | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum) |
| Checkpoint funcional validado | [`a3f1e78`](https://github.com/User-Hell/Contas-Alfa/commit/a3f1e784e469df548394d91bdeff6f898f03a258) |
| Base desta consolidação | `f47e87d`, registro documental do checkpoint funcional. Exportações Room registradas em `7146ed8`. |
| Workspace inspecionado | O diretório de trabalho desta sessão contém fontes anexadas e não é um checkout Git. Nenhuma alteração local de código ou patch não consolidado foi encontrada nesse diretório. Outros ambientes de execução não foram verificados. |
| Fase | G0 encerrado. G1 em andamento, com aceite integral em aberto nos 14 módulos. Publicação oficial atual em [Progresso](PROGRESSO.md). |

## Persistência

- Room 2.8.4, esquema 26. Migrações registradas de 1 a 26. Os JSONs 9–15 já estavam versionados. Os de 16–26 saíram dos checkpoints correspondentes, no [CI de recuperação](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306). A [proveniência e a cobertura](ROOM-SCHEMAS.md) incluem a lacuna de 1–8.
- ZIP com manifesto formato 2 e leitura dos formatos 1–2 dentro dos esquemas aceitos. Vínculos, inventário de mídias e recuperação de restauração fazem parte da validação. Cenários usam DataStore independente, payload de backup v6 e leitura de v1–v6.
- Room guarda a compra, a aquisição e os componentes do checkout. A antecipação vinculada atualiza o cartão e o checkout atomicamente, mantendo a cotação original. O histórico de diagnósticos e o filtro de Hábitos entram nas preferências exportadas.
- A cópia automática começa desligada. Ao selecionar pasta SAF, os padrões são semanal e cinco cópias gerenciadas. O usuário pode alterar frequência e retenção. A retenção considera os arquivos de propriedade registrada pelo app e só ocorre após validação do ZIP. CSV visível no Extrato é exportação de dados. PDF segue pendente em D12.

## Último bloco funcional

| Área | Commits | Entrega |
|---|---|---|
| Cartões e Compras | `07c67b6`, `b20bf80`, `367a3c1` | Antecipação e estorno vinculados ao checkout, custo efetivo por produto, restauração e leitura de histórico legado sem ID. |
| D10 | `99ac144`, `b20bf80` | Referências versionadas, reaplicação explícita e hipóteses por ocorrência de fonte oficial. |
| Limites e D09 | `9b5a3da`, `2370b44`, `a3f1e78` | Menu por categoria, linha de base persistida para alertas, avaliação periódica e diagnóstico de competências encerradas sem abrir Análises. |
| Planejar, Fixos, Reserva | `2370b44`, `a744c5e`, `c33fc86` | Atalhos e objetivos, categoria e início de recorrência, média essencial por categoria. |
| Calendário e D12 | `658cbb9`, `ba8c9f3` | Hábitos por categoria e filtro em backup, frequência automática configurável, retenção gerenciada, histórico e diagnóstico SQLite. |

## Validação e riscos

- [CI 47263174236](https://github.com/User-Hell/Contas-Alfa/actions/runs/47263174236), `a3f1e78`: compilação debug e androidTest aprovada, 128 unitários com resultado `PASSED` e 104/104 instrumentados. O CI de recuperação de schemas executou somente o KSP. O bloco documental dispensou nova execução da suíte Android.
- **Navegação Compose.** O [CI 47253243942](https://github.com/User-Hell/Contas-Alfa/actions/runs/47253243942) registrou novamente `SnapshotStateObserver` com acesso de múltiplas threads em `AppNavigationTest`. Os CIs [47261112407](https://github.com/User-Hell/Contas-Alfa/actions/runs/47261112407), [47261893449](https://github.com/User-Hell/Contas-Alfa/actions/runs/47261893449) e [47262824751](https://github.com/User-Hell/Contas-Alfa/actions/runs/47262824751) falharam na visibilidade de “Ver lançamentos do mês”. O arquivo histórico preserva os timeouts anteriores. A relação entre os sintomas e a causa raiz seguem sem comprovação.
- **Fixtures de migração.** Os CIs [47252926239](https://github.com/User-Hell/Contas-Alfa/actions/runs/47252926239), [47253243942](https://github.com/User-Hell/Contas-Alfa/actions/runs/47253243942), [47253444366](https://github.com/User-Hell/Contas-Alfa/actions/runs/47253444366) e [47253905241](https://github.com/User-Hell/Contas-Alfa/actions/runs/47253905241) encontraram ausência de caminho de 4 e 9 para 25/26 nos builders de `PlanningMigrationTest` e `PurchaseSimulationStorageTest`. Esses fixtures registravam as migrações somente até 24. Corrigido em `6dee8af`. [CI 47253997146](https://github.com/User-Hell/Contas-Alfa/actions/runs/47253997146) aprovou 98/98, seguido de [47254360115](https://github.com/User-Hell/Contas-Alfa/actions/runs/47254360115) com 99/99 e do checkpoint atual.
- **Histórico legado de Compras.** A regressão de leitura de registros sem ID de produto apareceu no [CI 47261112407](https://github.com/User-Hell/Contas-Alfa/actions/runs/47261112407) e foi corrigida em `367a3c1`. [CI 47262477700](https://github.com/User-Hell/Contas-Alfa/actions/runs/47262477700) aprovou 102/102.
- **D09.** A medição em 1 mil, 10 mil e 100 mil registros foi feita em Room **em memória**, no emulador e sem renderização da tela. O heap registrado foi pontual. O aceite de desempenho depende ainda de armazenamento persistente, tela completa, consultas frias e aquecidas e perfil de memória.

## Próximas ações

1. Fechar os cenários financeiros pendentes de [Compras §16.13](G1-COMPRAS-D07.md) e a invariância ampliada de D10. Exercer correção vinculada pela interface, faturas ajustadas, falha, recriação e restauração.
2. Completar editores de Fixos e origem parcelada da Reserva, diagnósticos D09, saldo de referência e navegação de Hábitos no Calendário e exportação PDF de D12 conforme a [matriz](G1-MATRIZ.md).
3. Validar notificações após recriação ou ausência do processo, backup automático com revogação e perda de processo, retenção em SAF e estabilidade da navegação. Medir D09 com o protocolo completo.
4. Conferir fidelidade e acessibilidade no Android, instalação limpa e atualização sobre o APK oficial anterior. A publicação depende do aceite e da autorização do mantenedor.

Consulte a [autorização G1](G1-AUTHORIZATION.md) para D01–D12, o pacote 93 e a precedência das fontes. As evidências anteriores estão no [WORK-HISTORY](WORK-HISTORY.md).
