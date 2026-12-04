# Mapa de investigação do Arcanum

Base técnica: `redesign/arcanum`. Consulte o [estado operacional](WORK-STATE.md) para checkpoint e testes. Caminhos Kotlin relativos a `app/src/main/java/br/com/contasalfa/`.

## Comece pelo sintoma

| Sintoma ou trabalho | Entrada do usuário | Caminho do dado | Testes que ajudam |
| --- | --- | --- | --- |
| Saldo, arco, renda, humor, fixo pendente | `feature/HomeScreen.kt` | `app/FinanceViewModel.kt` → `data/FinanceRepository.kt` → `finance/MonthlySummary.kt` e `HomeStatus.kt`. Comentários em `MascotContext.kt`. | `HomeStatusTest`, `FixedPaymentsLedgerTest` |
| Fixo com valor errado, duplicação ou estorno | `FixedCard.kt`, `ObligationPaymentSheet.kt` | `PlanningRepository.kt` → `ObligationSnapshot.kt` e `ObligationAccounting.kt` → DAOs Room. | `ObligationPaymentsTest`, `FixedPaymentsLedgerTest` |
| Parcela, fechamento de cartão ou saldo de fatura | `CardsScreen.kt` | `data/Cards.kt`, `finance/CardCalendar.kt`, `CardOverview.kt`, `CreditSchedule.kt`. | `CombinedCheckoutStorageTest`, `CreditScheduleTest` |
| Limite, reserva ou Plano do mês | `PlanningScreen.kt`, `CategoryLimitDialogs.kt` | `PlanningRepository.kt`, `CategorySpending.kt`, `HomeStatus.kt`. | `HomeStatusTest`, `PlanningCopyLimitsTest` |
| Extrato, busca, filtro, CSV | `TransactionsScreen.kt` | `FinanceRepository.kt`, `LedgerTransaction.kt`, `TransactionSearch.kt`, `TransactionCsv.kt`. | `TransactionTextTest`, `FixedPaymentsLedgerTest` |
| Cadastro, sugestão, frequentes ou recibo | `TransactionEditorScreen.kt`, `ReceiptScanner.kt` | `FinanceRepository.kt`, `ToolsDomain.kt`, `ReceiptDraft.kt`, `Money.kt`. | `ToolsDomainTest`, `ReceiptDraftTest`, `ReceiptScannerTest` |
| Lista, carrinho ou lançamento ao comprar | `ShoppingScreen.kt` | `ShoppingRepository.kt`, `CheckoutRecord.kt`, `CombinedCheckout.kt`. | `CombinedCheckoutStorageTest`, `BackupRegressionTest` |
| Simulação, conversão, preço ou juros | `PurchaseSimulatorSheet.kt` | `PurchaseSimulation.kt`, `PurchaseSimulationStorage.kt`, `ShoppingRepository.kt`. | `PurchaseSimulationTest`, `PurchaseSimulationStorageTest`, `PurchaseSimulatorScreenTest` |
| Cenário, nova referência ou hipótese por fonte | `GeneralSimulatorScreen.kt` | `ScenarioStore.kt`, `ScenarioSimulation.kt`, `ScenarioReferenceProjection.kt` | `ScenarioStoreTest`, `ScenarioSimulationTest` |
| Diagnóstico, recorrência ou desempenho | `InsightsScreen.kt` | `InsightDiagnostics.kt`, `InsightHistory.kt`, `FinanceTools.kt` | `InsightTrendEvidenceTest`, `InsightOfflineBenchmarkTest` |
| Projeção com mês errado ou informação ausente | `FinancialProjectionCard.kt` | `FinancialProjection.kt` e evidências por mês em `FinanceRepository.kt`. | `FinancialProjectionTest`, `FinancialScreensTest` |
| Vencimento aparece no dia errado | `CalendarScreen.kt` | `FinancialCalendar.kt`, `ObligationSnapshot.kt`, `CardCalendar.kt`. | `FinancialCalendarTest`, `LedgerCalendarTest` |
| Fechamento ou reajuste mudou o passado | `HistoryScreen.kt`, `ObligationPaymentSheet.kt` | `MonthlyClosing.kt`, `MonthlyClosingPlan.kt`, tabelas de revisão em `PlanningEntities.kt`. | `MonthlyClosingTest`, `MonthlyClosingStorageTest`, `FinancialCalendarTest` |
| Lembrete ausente ou repetido | `ToolsScreens.kt` | `tools/FinanceTools.kt`, `finance/ToolsDomain.kt`, `BackupToolSettings.kt`. | `ToolsDomainTest`, `BackupRegressionTest` |
| Dados ausentes após atualizar ou importar | `DataSettings.kt` | `ContasAlfaDatabase.kt`, `BackupFormat.kt`, `BackupRepository.kt`, `ContasAlfaApplication.kt`. | `PlanningMigrationTest`, `BackupRegressionTest`, `BackupDeviceScenario` |
| Tema, Gojo personalizado ou navegação | `SettingsScreen.kt`, `AppNavigation.kt` | `ContasAlfaTheme.kt`, `MascotMedia.kt`, `MascotMediaSettings.kt`, `ContasAlfaApp.kt`. | `ThemeContrastTest`, `AppNavigationTest`, `GifValidationTest` |

A tabela indica onde começar. Confirme o fluxo e o caso que cada teste cobre antes de concluir que há regressão.

## Instruções para outra IA

Passe a referência exata do commit e um relato com passos, valores fictícios e resultado esperado. Peça leitura do [Progresso](PROGRESSO.md), dos [Requisitos](REQUISITOS.md) e da [Arquitetura](ARQUITETURA.md). Use a [Interface](INTERFACE.md) para identificar a tela e os [Tutoriais](TUTORIAIS.md) para reproduzir. Solicite arquivo, função, evidência, grau de certeza e teste para cada achado. Autorize edição ou publicação separadamente. Informe quais arquivos já têm mudanças locais antes de compartilhar um checkout.

Em diagnósticos de dados, prefira registros fictícios. Arquivos de backup podem conter dados financeiros, preferências e imagens. A chave de publicação e a senha ficam fora do material compartilhado.
