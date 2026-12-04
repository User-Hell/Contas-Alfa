# Requisitos e cobertura das Partes 1–3

> Inventário histórico. As Partes 1–3 e suas marcações de cobertura descrevem o ciclo anterior. Os critérios aprovados da G1 estão na [autorização](G1-AUTHORIZATION.md) e no pacote 93. A [matriz G1](G1-MATRIZ.md) registra a cobertura atual.

Base examinada: `wip/parte-3` em `b000176`. **Implementado** indica fluxo ou regra presente no código. **Parcialmente implementado** indica cobertura incompleta ou divergência. **Não implementado** indica ausência da entrega solicitada. **Não validado** indica que a verificação exigida está pendente. Para resultados de execução, consulte [PROGRESSO.md](PROGRESSO.md).

## Regras comuns

| Requisito | Estado | Evidência ou lacuna |
| --- | --- | --- |
| Kotlin, Compose nativo, execução offline e ausência de IA externa | Implementado | `app/build.gradle.kts`, `ReceiptScanner.kt` e domínio local. |
| Uma fonte financeira, centavos exatos e soma de parcelas consistente | Implementado | `HomeStatus.kt`, `CreditSchedule.kt` e `PurchaseSimulation.kt`. Revisão transversal ainda pendente. |
| Preservar dados, applicationId e migrações aditivas | Implementado | Room esquema 12 e `br.com.contasalfa`. Teste sobre o APK anterior da entrega atual consta abaixo. |
| Preservar visual, proporções, posição e animações da Home, Gojo e arco | Não validado | Comparação visual completa da candidata em aparelho pendente. |
| Preservar funcionalidades, personalização e cores | Implementado | Tema, ajustes e controles existentes continuam expostos. Regressão final da candidata pendente. |
| Filtro do Extrato documentado e revisão visual avançada fora de escopo | Implementado | Filtro registrado como pendência. Nenhuma entrega específica de personalização avançada neste ciclo. |
| Testes, documentação, build assinado, tag crescente e release com SHA-256 | Parcialmente implementado | Partes 1 e 2 publicadas anteriormente. Parte 3 tem automação e regressão anterior, com verificação oficial bloqueada. |
| APK da Parte 3 em GitHub Releases e instalação sobre a 0.18.0 | Não implementado | Candidata sem asset e sem tag oficial. O teste de upgrade está não validado. |

## Parte 1 · Domínio e estabilidade financeira

| Requisito | Estado | Evidência ou lacuna |
| --- | --- | --- |
| Auditoria e integração do domínio a Home, Planejar e mascote | Implementado | `HomeStatus.kt`, `FinanceRepository.kt`, `HomeScreen.kt`, `PlanningScreen.kt`. |
| Separar saldo real, previsto, renda total, comprometido, margem e arco | Implementado | `MonthlySummary.kt` e `HomeStatus.kt`. Entradas futuras e obrigações abertas são consideradas separadamente. |
| Fixos pendentes e atrasados fora do saldo realizado; pagamento, estorno e diferenças de valor | Implementado | `ObligationAccounting.kt` e `ObligationSnapshot.kt`. Competência, vencimento e caixa são distintos. |
| Vínculos persistentes, parciais, descontos, acréscimos, edições, exclusão e estornos | Implementado | Room e repositórios de planejamento, faturas e cartões. Existe cobertura automatizada de operações e reversões. |
| Faturas e parcelas sem dupla contagem e atrasados entre meses | Implementado | Conciliação em `FinanceRepository.kt` e `Cards.kt`. Pendências anteriores entram na reserva atual, com histórico por competência. |
| Separar emoção de comentário e ampliar contexto do Gojo | Implementado | `HomeStatus.kt` e `MascotContext.kt`. A avaliação visual e variedade percebida em uso estão pendentes. |
| Plano do mês com fixos, parcelas, metas, limites e margem; alerta deficitário e deduplicação | Implementado | `PlanningScreen.kt`, `ToolsScreens.kt`, `FinanceTools.kt` e testes de transição no domínio. |
| Disponibilidade sustentável real/projetada, diária/semanal, metas e limites | Implementado | `HomeStatus.kt` calcula disponibilidade e déficit. Limites ficam como restrições e reservas fora do consumo. |
| Casos A, B, C, sem renda, saldo negativo, viradas, notificações, regressão e preservação visual | Parcialmente implementado | Testes unitários cobrem cenários de pagamentos e orçamento, incluindo os exemplos. Regressão da candidata e comparação visual completa estão pendentes. |

## Parte 2 · Simulação, projeções e calendário

| Requisito | Estado | Evidência ou lacuna |
| --- | --- | --- |
| Simulador com preço à vista, entrada, prazos e seis modalidades | Implementado | `PurchaseSimulatorSheet.kt` e `PurchaseSimulation.kt` cobrem à vista, sem juros, Price, acréscimo, valores manuais e total manual. |
| Juros no financiado, arredondamento determinístico, descontos, total e validações | Implementado | `quotePurchase` e testes de domínio. |
| Premissas Price e carência | Parcialmente implementado | A fórmula usa periodicidade mensal. Primeiro mês posiciona a parcela. A documentação formal de premissas merece conferência com o fluxo mostrado. |
| Comparação salva, edição, exclusão, impacto por competência, Gojo e déficit | Implementado | `PurchaseSimulatorSheet.kt`, `PurchaseSimulationStorage.kt` e `FinancialProjection.kt`. |
| Simulação sem efeitos reais e conversão explícita, atômica, identificada e sem duplicatas | Implementado | `ShoppingRepository.kt` e testes de armazenamento. Entrada realizada e obrigações futuras são registradas conforme a confirmação. |
| Projeções de 3, 6 e 12 meses; renda variável, recorrências, dados ausentes e fim de parcelas | Implementado | `FinancialProjectionCard.kt`, `FinancialProjection.kt` e dados mensais do repositório. |
| Cenários temporários na projeção de Planejar | Parcialmente implementado | O impacto de cenários é exibido no simulador. Planejar mostra a visão base de 3, 6 e 12 meses. |
| Calendário com eventos previstos/realizados e acesso aos registros | Implementado | `CalendarScreen.kt`, `FinancialCalendar.kt` e rotas de edição/pagamento. |
| Lembretes vinculados à situação atual, antecedência, edição e quitação | Parcialmente implementado | O worker reavalia os registros elegíveis, preservando antecedência e excluindo quitados. Evidência de reagendamento e cancelamento ponta a ponta após cada edição é incompleta. |
| Testes de compra, conversão, dados ausentes, calendário e migrações | Parcialmente implementado | Cobertura unitária e Android existente. Matriz de todos os cenários em dispositivo e regressão oficial da candidata pendentes. |

## Parte 3 · Fechamento, histórico e backup

| Requisito | Estado | Evidência ou lacuna |
| --- | --- | --- |
| Original, atualizado e realizado para entradas, despesas e economia | Implementado | `MonthlyClosing.kt`, `MonthlyClosingPlan.kt` e `HistoryScreen.kt`. Captura manual uma vez por mês. |
| Categorias acima do limite, pendências, atrasos, saldo e comparação | Parcialmente implementado | Mostra categorias e totais. Compara saldo do mês anterior. Falta discriminar obrigações no próprio fechamento e ampliar comparações históricas. |
| Corrigir realizado histórico preservando o plano original | Implementado | O fechamento consulta o realizado e grava o original com inserção que ignora conflito. Meses sem captura têm original ausente. |
| Reajuste futuro e alteração retroativa intencional | Parcialmente implementado | Reajustes começam no mês seguinte. Ajuste de ocorrência está separado. Alteração retroativa em série não aparece no fluxo. |
| Transição de saldo, reservas, metas, atrasados, entradas e datas sem duplicar caixa | Parcialmente implementado | Competência e caixa são distintos. A documentação registra o comportamento observado. Transporte explícito e todas as transições ainda precisam de validação funcional. |
| Histórico de previsto, efetivo, vencimento, pagamento, descontos, acréscimos e parciais | Parcialmente implementado | Registros e movimentos existem. Visualização unificada de todas as competências e diferenças no histórico está incompleta. |
| Histórico de valores, reajustes e custos anuais | Parcialmente implementado | Série por vigência, valor realizado no ano e previsão em aberto até dezembro. Falta apresentar custo anual total projetado como indicador próprio. |
| Backup ZIP offline versionado com dados financeiros, histórico, simulações, preferências e mídias | Implementado | `BackupFormat.kt`, `BackupRepository.kt` e seletor Android. Verificação por inventário no formato 2. |
| Restauração com confirmação, vínculos, compatibilidade, rejeição segura e recuperação de interrupção | Implementado | `DataSettings.kt`, transação Room, registro local e recuperação no início. O formato 1 tem a limitação de não declarar inventário. |
| Backup consistente entre Room, configurações e mídia sob concorrência | Não validado | O journal trata a interrupção da restauração. Consistência ponta a ponta da exportação concorrente precisa de teste. |
| Restauração e reagendamento sem duplicar lembretes | Não validado | Preferências, atualização do estado e WorkManager conectados. Confirmação em dispositivo após restore e para contas quitadas pendente. |
| Imagens e GIFs íntegros, ZIP corrompido, incompleto, incompatível e falhas de restauração | Parcialmente implementado | Validação estrutural e testes presentes. Cobertura de decodificação de todos os quadros e versões Android precisa de revisão. |
| Revisão geral, regressão das três partes e verificação visual | Não validado | Logs em [PROGRESSO.md](PROGRESSO.md). |
| Documentação, workflow reproduzível e release verificada | Parcialmente implementado | Estes documentos e o workflow existem. A assinatura oficial, atualização e publicação da 0.19.0 estão pendentes. |

Atualize esta matriz quando chegar código ou evidência nova. Vincule mudanças ao commit analisado e mantenha resultados de execução separados da inspeção estática.
