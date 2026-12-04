# Interface do Arcanum

Inventário por leitura de `redesign/arcanum`, checkpoint funcional `a3f1e78`. Caminhos Kotlin relativos a `app/src/main/java/br/com/contasalfa/`. O [aceite por módulo](G1-MATRIZ.md) e os [resultados de CI](WORK-STATE.md) são registrados separadamente.

## Navegação e telas

`app/AppNavigation.kt` define quatro abas na barra inferior. O botão **+** central abre Novo lançamento. `app/ContasAlfaApp.kt` liga rotas, retorno, folhas modais e estados compartilhados. O Extrato mantém a seleção da aba nas rotas de calendário, visão geral, histórico e lista detalhada.

| Tela ou fluxo | Superfícies e ações | Código |
| --- | --- | --- |
| Início | Cabeçalho, seletor de mês, card com Gojo, arco e saldo, avisos, vencimentos, limites e fixos | `feature/HomeScreen.kt`, `feature/OverviewCards.kt`, `feature/FixedCard.kt`, `mascot/MascotCard.kt` |
| Extrato e lista detalhada | Seleção de período, busca, filtros, categorias, linhas de lançamentos, edição e exportação CSV ou PDF do recorte visível | `feature/TransactionsScreen.kt`, `feature/CategoryTag.kt` |
| Visão geral | Comparação mensal, entradas, saídas, categorias e navegação para o Histórico | `feature/InsightsScreen.kt` |
| Histórico | Navegação por mês, saldos, fechamento, captura do plano original, cartão expandível da fatura, categorias e atalhos para lançamentos | `feature/HistoryScreen.kt` |
| Calendário | Agenda em grade ou lista, fluxo realizado, Hábitos por categoria e projeções de compromissos | `feature/CalendarScreen.kt` |
| Listas | Compras, carrinho, revisão e checkout combinado, desejos, coleções, galeria e histórico de aquisições | `feature/ShoppingScreen.kt` |
| Simulador | Cenários isolados com referências versionadas, hipóteses vinculadas e comparação. Compras tem simulador próprio e conversão explícita | `feature/GeneralSimulatorScreen.kt`, `feature/PurchaseSimulatorSheet.kt` |
| Planejar | Plano do mês, editor, distribuição, carrossel de objetivos e atalhos. Limites tem menu por categoria | `feature/PlanningScreen.kt`, `feature/FinancialProjectionCard.kt`, `feature/CategoryLimitDialogs.kt` |
| Fixos | Central de recorrências, Assinaturas, histórico, baixa variável e estorno. Cadastro semanal/quinzenal com data âncora e editor de observação, ícone e cor | `feature/FixedCenter.kt`, `feature/SubscriptionsScreen.kt` |
| Metas e Reserva | Destinos próprios, aportes e retiradas, planejamento e despesas essenciais | `feature/ReserveLedgerPanel.kt`, `feature/EssentialCostsEditor.kt` |
| Cartões | Carteira, faturas, histórico, pagamentos, antecipação e estorno de parcelas | `feature/CardsScreen.kt` |
| Novo lançamento e edição | Folhas de entrada, pagar/receber, datas, descrição, categoria, parcelamento, sugestão/frequentes e leitura local de recibo | `feature/TransactionEditorScreen.kt`, `feature/ReceiptScanner.kt` |
| Detalhe da obrigação | Valor original, em aberto, pagamentos parciais ou quitação, estorno, edição mensal e reajuste futuro nos fixos recorrentes | `feature/ObligationPaymentSheet.kt` |
| Ajustes | Tema, papéis semânticos, privacidade, navegação, Home, Kyu, backup local, limpeza de prévias e diagnóstico exportável | `feature/SettingsScreen.kt`, `mascot/MascotMediaSettings.kt`, `feature/DataSettings.kt` |
| Ferramentas | Drawer com Cartões e parcelas, Vencimentos e lembretes, Alertas do plano, Projeção de compras e Frequentes e sugestões | `feature/ToolsScreens.kt`, `app/ContasAlfaApp.kt` |
| Importar backup | Seletor Android, prévia, confirmação, mesclar ou substituir, estados de progresso e erro | `feature/DataSettings.kt` |

## Sistema visual

- `app/ContasAlfaTheme.kt` usa HCT e `SchemeTonalSpot` para gerar cores Material 3 a partir do acento e do modo claro ou escuro. Valores de entrada têm acento semântico próprio.
- `AlfaTokens` define padding de tela de 18 dp, espaço de 8 dp, cards de 22 dp, folhas de 30 dp e formato de pílula. A barra inferior usa superfície de 27 dp, borda e elevação, com botão central de 48 dp. A compilação contém Barlow ExtraBold para títulos e cifras em destaque. Título de exibição de 34 sp. Número de destaque de 56 sp.
- `feature/FinanceUi.kt` reúne a moldura de tela e componentes financeiros. `ArcanumPanel.kt` e `ArcanumSheet.kt` fornecem painéis, seletores e folhas de formulário. Os estados expandíveis, navegação e mascote têm comportamentos próprios nos arquivos das telas. O arco e os estados do Gojo ficam integrados à Home.

## Limitações observadas

- A densidade visual varia entre telas. O Histórico apresenta três conjuntos de indicadores em sequência vertical. A projeção lista um card ou bloco por mês, o que alonga Planejar para horizontes maiores.
- Há dimensões locais além dos tokens, como os raios próprios da barra inferior e do botão de adicionar. A combinação pode ser deliberada. A coerência entre raios, espaçamentos e hierarquia precisa de conferência em aparelho.
- O filtro do Extrato tem comportamento incorreto já registrado. A nota descreve uma pendência funcional, mesmo que os controles estejam visíveis.
- A fidelidade às imagens de referência, a preservação pixel a pixel da Home e do arco, a leitura por TalkBack, escalas de fonte e a redução de movimento em todos os fluxos continuam sem validação visual completa para a G1. A inspeção de código comprova a estrutura dos componentes, com alcance diferente de uma comparação renderizada.


## Roteiro para uma revisão visual

1. Escolha uma tela e registre capturas de antes da mudança. Na Home, use o mesmo mês e os mesmos valores para comparar saldo positivo, negativo e sem renda. Inclua tema claro e escuro.
2. Para alterar o estilo do app inteiro, comece em `app/ContasAlfaTheme.kt` e confira `feature/FinanceUi.kt`, `ArcanumPanel.kt` e `ArcanumSheet.kt`. Para uma única tela, ajuste o componente mapeado acima e evite mudar tokens globais.
3. Para Home e Gojo, comece em `feature/HomeScreen.kt`, `feature/OverviewCards.kt` e `mascot/MascotCard.kt`. Preserve os dados e estados fornecidos pela camada financeira. Para a barra inferior, use `app/AppNavigation.kt`.
4. Confira contraste, fontes ampliadas, áreas de toque, navegação de volta, movimento reduzido e folhas com teclado aberto. Use `ThemeContrastTest`, `AppNavigationTest` e `FinancialScreensTest` como pontos de partida. Compare capturas no mesmo tamanho de tela.
