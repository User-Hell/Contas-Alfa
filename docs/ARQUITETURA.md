# Arquitetura do Arcanum

Aplicativo Android nativo, Kotlin, Jetpack Compose, Material 3, Room e WorkManager. Funciona offline em execução. As dependências e o modelo OCR podem exigir rede no build. O applicationId é `br.com.contasalfa`. Os caminhos Kotlin abaixo são relativos a `app/src/main/java/br/com/contasalfa/`.

| Área | Responsabilidade | Arquivos |
| --- | --- | --- |
| Inicialização | Repositórios, recuperação de backup interrompido, entrada do app | `ContasAlfaApplication.kt`, `MainActivity.kt` |
| Aplicação | Navegação, composição de dependências, estado e operações assíncronas | `app/ContasAlfaApp.kt`, `app/AppNavigation.kt`, `app/FinanceViewModel.kt` |
| Apresentação | Telas, painéis, componentes e formulários | `feature/`, `mascot/`, `app/ContasAlfaTheme.kt` |
| Domínio | Orçamento, disponibilidade, projeções, simulações, calendário e fechamento | `finance/` |
| Persistência | Entidades, DAOs, consultas transacionais, repositórios e DataStore | `data/` |
| Serviços locais | Notificações, backup ZIP, cópias automáticas via WorkManager | `tools/FinanceTools.kt`, `backup/` |

## Dinheiro e fontes de verdade

- `finance/HomeStatus.kt` calcula `MonthlyBudget` a partir de `MonthlySummary`. O saldo real usa entradas recebidas e despesas pagas. O previsto acrescenta entradas ainda previstas e deduz obrigações abertas da competência. O arco e o humor usam o realizado e o ritmo de gastos. Obrigações futuras alimentam comentários e projeções.
- `data/FinanceRepository.kt` reúne lançamentos, movimentos de pagamentos, faturas, fixos, limites e metas em transações Room. `data/ObligationSnapshot.kt`, `data/ObligationAccounting.kt` e `data/Cards.kt` conciliam competência, vencimento e data de caixa. Pendências anteriores compõem a reserva para disponibilidade atual. Os registros preservam sua competência.
- Reservas e gastos são tratados separadamente. A disponibilidade limita novos gastos a zero quando o resultado é deficitário e distingue caixa disponível de disponibilidade projetada. `finance/CategorySpending.kt` fornece o gasto aplicável aos limites.
- Dinheiro persistido usa `Long` em centavos. `finance/Money.kt` fornece entrada e formatação. `finance/CreditSchedule.kt` distribui centavos do parcelamento e `finance/PurchaseSimulation.kt` calcula condições e taxas com `BigDecimal`. Razões do arco e da interface são proporcionais.
- `finance/FinancialProjection.kt` usa o orçamento de cada competência e evidências de dados explícitos ou recorrentes. `finance/FinancialCalendar.kt` combina eventos de vencimento e caixa. `finance/MonthlyClosing.kt` adapta `MonthlyBudget` à comparação original, atualizada e realizada.

## Banco e migrações

`data/ContasAlfaDatabase.kt` usa o esquema 28 e Room 2.8.4. A aplicação registra as migrações consecutivas de 1 a 28 em `ContasAlfaApplication.kt`. A cobertura dos JSONs em `app/schemas/` e sua proveniência ficam em [Schemas Room](ROOM-SCHEMAS.md).

| Estruturas | Papel |
| --- | --- |
| `transactions`, `ledger_transactions` | Lançamentos e visão de extrato |
| `fixed_items`, `monthly_payments`, `obligation_payments` | Modelos de recorrência, ajuste por competência e movimentos de pagamento |
| `credit_statements`, `recurring_statements`, `bank_cards`, `card_purchases`, `card_invoices` | Crédito manual, projeção de fatura, cartões, compras e faturas |
| `monthly_budgets`, `category_limits`, `monthly_savings` | Planejamento, limites e reservas |
| `shopping_items`, `purchase_simulations` | Listas, simulações salvas e vínculos de conversão |
| `monthly_closing_plans` | Primeira captura por competência, inserção que ignora conflito. Migração 10 → 11. |
| `fixed_amount_revisions` | Reajustes por identificador e mês efetivo. Migração 11 → 12. |

Recorrências semanais e quinzenais registram a data âncora e usam chaves de ocorrência derivadas da série e da data prevista. Razão e calendário preservam o dia efetivo, ainda que a competência configurada inclua datas de um mês civil vizinho.

## Persistência de cenários e checkout

`data/ScenarioStore.kt` guarda cenários e revisões em DataStore independente, com backup interno v8 e leitura de v1–v8. O cenário consome uma referência congelada somente para leitura. Hipóteses por vigência guardam as ocorrências capturadas. Metas e Reserva são fontes imutáveis para hipóteses adicionais. A retirada simulada respeita o saldo congelado e não é classificada como receita. Limites do dia a dia e economia do plano usam os valores do orçamento canônico. `data/CheckoutRecord.kt` e `data/ShoppingRepository.kt` mantêm o registro e a cotação original da aquisição. A antecipação vinculada em `data/Cards.kt` atualiza o componente e o checkout na mesma transação e o domínio recalcula o custo efetivo.

## Notificações, backup e personalização

- `tools/FinanceTools.kt` usa preferências locais, trabalho periódico único, chave por ocorrência para lembretes e controle diário de transição para alertas de déficit. Os limiares de Limites usam referência persistida por competência e verificação periódica. A mesma rotina registra evidências de diagnósticos de competências encerradas. A restauração reavalia as preferências e limpa a referência observada.
- `backup/BackupRepository.kt` combina Room, DataStore, preferências das ferramentas e arquivos do mascote. `BackupFormat.kt` lista tabelas e valida versões, vínculos e inventário SHA-256 no formato 2. `GifValidation.kt` valida a estrutura GIF. `WeeklyBackup.kt` conserva o identificador do worker anterior. Usa WorkManager e uma pasta autorizada via SAF. `AutomaticBackupSettings.kt` guarda frequência, retenção, histórico e propriedade dos arquivos no aparelho. O ZIP é validado antes da poda das cópias gerenciadas.
- Durante a importação, um ZIP de recuperação guarda o estado externo anterior. Um marcador SQL é confirmado junto com os dados Room. Ao iniciar, a aplicação usa esses dados para recuperar uma importação interrompida. A validação em Android da atualização oficial segue pendente.
- `data/PreferencesRepository.kt` guarda preferências de tema, cor, privacidade e mascote. `mascot/MascotMedia.kt` e `MascotMediaSettings.kt` tratam mídia personalizada por expressão. `finance/MascotContext.kt` e `mascot/MascotController.kt` tratam apresentação e comentários.

## Build e referência operacional

`app/build.gradle.kts` define versões e assinatura. `.github/workflows/android.yml` compila e testa no mesmo runner. `.github/workflows/release.yml` é manual e usa Secrets para a chave persistente. `.github/scripts/verify-release.sh` compara pacote, versão e assinatura e testa instalação sobre o APK anterior. `.github/scripts/publish-release.sh` publica e confere o digest do asset. Na G1, `.github/workflows/redesign-validation.yml` compila, executa unitários e roda instrumentação offline com assinatura descartável. As evidências por commit ficam no [WORK-STATE](WORK-STATE.md).
