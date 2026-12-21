# Arcanum 93 · cobertura de implementação

Base observada em b886785. Cada linha associa uma rota da matriz ao código a conferir. Todas aguardam a rodada visual consolidada. Os commits são locais e as capturas da base não demonstram o resultado atual.

| Rota | Implementação e estado a conferir | Commit |
|---|---|---|
| home | BudgetDial, recorte do Kyu, atalhos e alerta de saldo negativo | 46dd56f |
| extrato | TransactionsScreen, agrupamento por data, detalhes ao tocar e exclusão por gesto | d461893 |
| cartoes | CardsScreen, seleção antes das cobranças, blocos fechados e atrasados | 7a958a2 |
| parcelas | InstallmentList, anel de 96 dp, Até este mês e Futuro sem presumir pagamento | 2f25b6c |
| histcartoes | AnnualInvoiceHistory, filtros, valor pago e estado por mês | 2f25b6c |
| planejar | PlanningScreen, ordem fixos, cartões, limites e economia, barras de 28 dp já presentes | b886785 |
| editarplano | PlanEditor, entradas, compromissos e valor acima do controle de poupança | e165c98 |
| limites | PlanningScreen, coluna empilhada invertida, segmentos por categoria | 29f2516 |
| metas | ReserveLedgerPanel, colunas de 94 × 126 e seleção | 29f2516 |
| meta | GoalWhatIf, curvas, aporte mensal, extra, rendimento e estado concluído | 29f2516 |
| reserva | ProtectionPanel, autonomia, ações e aporte | d919ad3 |
| despesasesc | EssentialCostsEditor, fontes e totais por linha | d919ad3 |
| objreserva | ContributionPlanEditor, meses ou valor e aporte habitual | d919ad3 |
| recomposicao | ProtectionChoice, proteção anterior ou objetivo completo e encerramento | d919ad3 |
| histreserva | ReserveLedgerPanel, busca, filtros e agrupamento por competência | d919ad3 |
| listas | ShoppingScreen, cartões de produto e barra fora do conteúdo rolável | 43387aa, 46dd56f |
| fichaitem | ShoppingScreen, foto, situação e ações | 43387aa |
| checkout | CheckoutReview, itens e resumo com duas ações independentes | 43387aa |
| confirmacompra | CheckoutReview, data local, rascunho, método e opções avançadas | 2e5d6e4 |
| aquisicoes | AcquisitionHistory, seleção de mês e acumulado | 43387aa |
| filtroscompras | ShoppingSelectionSheet, contagem, ordem e nenhum resultado | 43387aa |
| colecoescompras | CollectionManager, seleção, criação e edição | 43387aa |
| visao | LedgerSeries e curva acumulada com seleção por ponto ou linha | 567ea0d |
| gastos | InsightsScreen, total do extrato, anel dos limites e variação mensal em reais ou percentual | e165c98 |
| evolucao | LedgerSeries e LedgerMeasure, intervalos com escala comum e saídas negativas | 567ea0d |
| diagnostico | InsightsScreen, filtros e detalhes por sinal, revisão da sessão | 7a958a2 |
| habitos | CalendarHabits, seleção por faixa e registros sem horário | 7a958a2 |
| planorealidade | PlanComparison, eixo central e desvios | 7a958a2 |
| projecao | FinancialProjectionCard, horizonte de seis meses e reconciliação | 7a958a2 |
| simulador | GeneralSimulatorScreen, trajetórias, hipóteses e resumo | 7a958a2 |
| agenda | CalendarScreen, marcadores e seleção do dia 18 no teste | e165c98 |
| fixos | FixedCenter, recorrências e histórico disponível mesmo sem resumo | 7a958a2, d461893 |
| assinaturas | SubscriptionsScreen, seleção no anel e cobranças ordenadas | 7a958a2 |
| histfixos | FixedRealizationHistory, mensal e anual | 7a958a2 |
| ajustes | SettingsScreen, grupos e separadores | d461893 |
| aparencia | SettingsScreen, Escuro, Claro e Sistema sem trocar os valores salvos | d461893 |
| layout | SettingsScreen, quatro predefinições e prévia | 9445e96 |
| kyu | SettingsScreen, avatar, frase e expressão atual | 9445e96 |
| expressao | KyuExpressionEditor, alternância, inclusão e edição por linha | 2e5d6e4 |
| graficos | ChartPreviewScreen, escala, colunas, mapa de calor e legenda | 9445e96 |
| navegacao | NavigationEditor, setas disponíveis, prévia e restauração | 9445e96 |
| notificacoes | NotificationPreferences, seletor nativo e horário anterior | 2f25b6c |
| prefs | SettingsDestination, data expansível e grupos | 9445e96 |
| backup | DataSettings, último backup, criação e restauração | 9445e96 |
| dados | DataSettings, uso real, exportação, diagnóstico e gerenciamento | 2f25b6c |

## Diferenças que dependem de registros

A cena isolada de 5bcd387 não cria motivos de retirada, horários de compra, métodos antigos ou pagamentos inexistentes. Em dezembro o HTML informa R$ 386,90 de consumo no limite de Alimentação e R$ 246,90 na soma dos lançamentos dessa categoria. O teste isolado de apresentação pode usar os contadores do HTML. O caminho real calcula o consumo pelo repositório. Não force o resultado com lançamentos artificiais. Mantenha a distinção entre amostras de componentes e navegação completa.

Consulte [candidato local](candidato-local.md) para assinatura e ensaio de atualização.
