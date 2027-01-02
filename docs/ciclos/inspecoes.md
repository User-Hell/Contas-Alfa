# Inspeções sem crédito de melhoria

- A v0.20.9 apresenta dois padrões no cadastro de produtos. ShoppingScreen cria o produto numa sequência de perguntas, com opções contextualizadas, criação de coleção na própria etapa e escolha de mídia ao fim. ShoppingEditor agrupa preço e nome, usa seletores segmentados e revela os dados menos frequentes sob Mais detalhes. A criação e a edição usam o mesmo vocabulário, com densidades diferentes. Usar o segundo padrão para edição e o primeiro para entrada guiada, sem esconder validações ou dados de uma operação.
- O assistente de lançamento reutiliza RegistrationWizard, mas o atraso de avanço, o espaço de correção e as escolhas condicionais diferem de Compras. O fluxo precisa voltar da revisão à forma de pagamento e ocultar os campos de crédito quando Pix é escolhido.
- A execução 52916017366 validou o checkpoint 4bcede2 antes das mudanças sistêmicas. Não serve como prova das alterações seguintes.
52918475128 • e99c1bc • As duas larguras concluíram gasto, edição para Pix, persistência e desfazer. Falha posterior em item02 nas duas larguras. O seletor de texto aceitava a busca atrás do diálogo. Correção 3fbd2fc limita a seleção ao formulário. Planejar e Análises quebravam a última letra a 320 dp e escala 1,3. Rótulos reduzidos e nomes de acessibilidade integrais aguardam nova execução.
52919912969 aprovado em 04e5560. Foram exigidas as duas jornadas FormJourneyTest em 320 e 390 dp. O endpoint de logs retornou 403 e o conector encerrou o transporte. Nenhuma inspeção visual atribuída a essa execução.

52921472706 • 6e16f2c • CI concluído com sucesso. Asserções individuais de interface e persistência nas duas larguras descritas em evidencias.txt. Job 163842365292 sem inspeção manual das imagens, pois o conector fechou o transporte e a API de registros recusou acesso ao arquivo. A prévia de foto com mídia e falha de leitura requer exercício específico.

Próximo bloco — incluir no ensaio a abertura da seleção de imagem com mídia sintética e erro, o retorno à coleção e a revisão das seleções de prioridade, destino e status. Registrar resultados de layout por unidade no resumo do CI sem depender do download dos logs. Conferir em sequência cartão, recorrência e movimentação de reserva pelo ponto de entrada real. Nenhuma etapa deve trocar o tema ou distribuir arquivos.

52975691954 • 801a238 • Compilação, AdvancedDraftTest e grupos de 32 e 14 testes passaram. A jornada de itens parou nas duas larguras ao procurar a coleção após a volta. Nenhuma comprovação de foto nesta execução. Capturas internas recuperadas até a etapa de prioridade. O teste passou a restringir a volta à janela ativa em 977448b. A tela Frequentes mostra dados, portanto o estado vazio continua pendente.

52977132306 • 977448b • Compacto passou por todos os passos, incluindo relação com Casa e remoção da associação ao desfazer. No padrão falhou a visibilidade de Criar e selecionar após abertura do subeditor. A causa provável era a disputa de espaço com lista e teclado. cb0fb2d substitui a lista pelo editor durante a criação. Não houve inspeção do seletor de arquivos do Android, apenas do fluxo do app com resposta de intent simulada.

52978517107 • c1b9147961d1ee3d82aa500e2eb8baa1f2082b85 • CI aprovado. FormJourneyTest passou em 320×720 a 1,3 e 390×844 a 1,0 com a seleção de mídia simulada, recuperação de erro, associação, revisão e desfazer. AdvancedDraftTest em 320 dp confirmou rascunhos sem persistência indevida, recuperação de dia 32 e seleção da cor no cartão avançado. Não representa aprovação de todos os fluxos.

Retomada — priorizar as etapas internas de pagamento de fatura cards/04 e movimento de Reserva emergency-reserve/06, depois a edição de recorrência. Usar a infraestrutura AdvancedDraftTest e o relógio sintético existente. Exercitar também a revisão de item sem preço e o estado vazio de Frequentes. Manter aberta a inspeção das unidades com contagem pendente e das opções avançadas ainda sem ensaio individual.

52980598936 • 77eecba7f81c78473d7bb8417f0c9520119f617e • CI aprovado. Inspeção das 16 capturas compact-movement em 320 × 720 com fonte 1,3. Treze avanços documentados. A grade de dois ícones em bills ocultava os saldos apesar do avanço funcional. Correção b0e3f51 encaminha opções detalhadas à lista e exige saldo no nó do cartão. A captura appearance mostra contador e ícones, sem alcançar as amostras de cor. Recibo parcial verificado, quitação total ainda pendente.

Retomada — conferir bills e payment-kind de b0e3f51, validar quitação e tentativa de repetir pagamento na mesma data. Fazer jornada de Metas financial-goals/04 com seleção, excesso, revisão, recibo e desfazer. Corrigir quebra de nome em linhas de recorrências estreitas (fundo de remove), alcançar cores de fixed-center/03 e testar edição de pagamento. Continuam abertos item sem preço e Frequentes vazio.

52982418254 • a39ac44 • Sucesso. Seleção dupla e modalidades conferidas em bills e payment-kind. Controles da central conferidos em standard-rota-fixed-center e compact-rota-fixed-center.

52982972632 • 6ad6a12 • Sucesso. Inspeção de goal-summary, goal-picker, goal-choice, goal-excess, goal-review, goal-receipt, agenda, duplicate, edit-payment e settled em 320×720 a 1,3. Quitação de 780 confirmada com valor e desfazer no repositório. A edição do movimento de 25,90 devolveu o rascunho de 12 após Voltar sem alterar pagamentos. O ensaio de edição foi no cartão, não na recorrência. A data fixa duplicada no campo inativo e a legibilidade das metas motivaram 209d4e5. O teste de repetição não validou troca de cartão.

Inventário ampliado para separar as confirmações de trava e reabertura, antes ausentes. Próxima conferência em invoiceDecisions, incluindo early, bank, adjust, lock e reopen. Inspecionar também goal-summary e edit-payment após 209d4e5. Em seguida exercitar troca de cartão no histórico, edição da recorrência em fixed-center/p06, cancelamento e encerramento de parcelas, arquivo da meta e pendências de Compras sem preço e Frequentes vazio.

### 53039601970 • Dados e compras

Em 320 dp e fonte 1,3, as duas sequências de redefinição identificam o alcance no primeiro passo e distinguem o comando destrutivo no segundo. Conferi também cache, preferências e diagnóstico. O teste cancelou as sequências e comparou os lançamentos, sem executar exclusão. A captura de compras exibe duas marcas de seleção e o resumo aplicado no estado vazio. As composições de backup e armazenamento mostram os agrupamentos previstos. Retenção, histórico preenchido e importação ainda precisam de evidência própria.

### 53040280212 • Preferências, lembretes, formulários e orçamento

Os recortes compactos confirmam a recuperação da busca, o período mensal, o horário separado e as linhas de vencimentos. O teclado deixa o cancelamento acessível no aviso padrão. No individual, o atalho de sete dias para 18/12 indica 11/12. No cadastro de compras, o nome substitui o preço ausente e o recibo apresenta destino e valor. Em Frequentes vi somente o conjunto preenchido. Na composição de Limites conferi a categoria excedida e a visão geral. Em Projeção vi a série de três meses positiva, sem testar lacunas ou valores negativos. A captura da Home não chega aos vencimentos. O seletor de ícones e o da agenda revelaram fundos visualmente idênticos, corrigidos após esta execução.

Próximo bloco: verificar os três editores de ordem e a seleção em Ajustes, depois abrir os fluxos de copiar/remover limites e editar premissas com dados sintéticos, incluindo cancelamento e retorno.

### Lote de planejamento

0c00645 também refina quatro unidades com uma primeira rodada pendente. Em planning-limits/p01 a cópia identifica origem e destino e permite limpar ou refazer toda a seleção. Em planning-limits/p02 ambas as entradas utilizam a mesma confirmação com aviso de encerramento recorrente. Em tool-projection/01 a linha inteira aciona a hipótese. Em tool-projection/p01 a edição antecipa o cenário do mês antes de aplicar. Os aperfeiçoamentos integram as rodadas abertas, sem contar uma segunda rodada sobre a mesma evidência.

### 53042094271 • Editores

Em estrutura-editor e estrutura-previa, normal e estreito, conferi os controles de ordem e remoção de Bento e a rolagem até a prévia e o rodapé. O fundo da densidade não indicava a opção com clareza, e os exemplos de fatura e vencimentos eram idênticos. A segunda rodada trata essas duas diferenças. Nos recortes movement-agenda-choice e movement-icon-choice a escolha ativa ganhou fundo verde, ícone e marca legíveis. Este resultado não valida o editor genérico nem a ordem da barra.

### Inventário de Análises

InsightsScreen alterna para Evolução financeira e Plano × Realidade com título, retorno, rolagem e tarefas próprias. As duas unidades internas da Visão mensal estavam ausentes. Os filtros e estados de expansão permanecem nas respectivas unidades.

### 53043186904 • Planejamento e editores

Após corrigir o parâmetro de toggleable apontado por 53042620623, a execução 53043186904 passou. Examinei em 320 dp com fonte 1,3 as capturas de ordem da barra, cópia, edição e remoção de Livros, premissas e margens, Planejar e editor, as cinco etapas percentuais, revisão e comprovante e o ciclo semanal de Lazer após escolher categoria. O ensaio de limite copiou de novembro para dezembro, cancelou e confirmou remoção, comparando o conjunto anterior. No semanal, a regra persistida retornou ao conjunto inicial após a remoção. No assistente de percentuais, a revisão ainda não tinha alterado preferências e desfazer recuperou o conjunto anterior. A distribuição repetia o valor restante no texto de apoio. A seleção de barra flutuante também tinha pouco contraste, já tratada no componente em 4b7d0a7.

O registro não cobre nem confirma o retorno aos valores dos registros, o aviso customizado, as sugestões de categoria ou a gravação de uma edição de Livros. As capturas de Diagnóstico mostraram duas taxonomias para as mesmas prioridades e nenhuma forma direta de abrir os sinais pelos contadores.

### 53045190620 • Análises

Recuperei a execução existente de 7c7d83b. Em 320 dp e fonte 1,3, analysisModules mudou ordem, selecionou espaçamento compacto e acionou restaurar em Visão mensal. A captura modules-density mostra situação financeira no topo, enquanto modules-order mostra composição das despesas. Examinei ainda plan-compare, evolution e categories, além das duas prévias Bento. A imagem evolution não alcança as datas dos intervalos. A legenda de categories está legível, mas chama de total o recorte das categorias com limite. O novo ensaio precisa mostrar as datas e a seleção na legenda. Nenhum desses resultados comprova o funcionamento do editor nos demais destinos.

### 53077606066 • Limites, plano e análises

Em 320 dp e fonte 1,3, copy-empty-month mostra o par de competências e quatro categorias selecionadas. A jornada confirma que janeiro estava vazio e continuou vazio após cancelar. Não confirmou gravação no mês vazio. Suggestions e suggestion-review mostram a passagem da linha de Mercado ao editor com R$ 400. Alert-choice e diagnosis-invalid mantêm ações acima do teclado. Diagnosis-band diferencia urgência e revisão. Intervals identifica a primeira semana. Category-selection mostra Alimentação sob o recorte de categorias com limite. Plan-review apresenta o restante em destaque e o acesso à edição por linha.

### 53078094727 • Simulador

Examinei 15 capturas da jornada simulation em 320 dp com fonte 1,3. Na primeira imagem Criar cenário aparece bloqueado com mensagem de referência indisponível antes de carregar. A jornada conseguiu criar em seguida. Convém distinguir carregamento de indisponibilidade. O recibo de cenário explica Concluir, mas Cadastrar outro ainda tem maior destaque. A revisão da compra mostra o efeito de R$ 120 na margem de janeiro e o comprovante identifica o cenário. A imagem sim-detail mostra o topo, sem a linha de ativação. O teste abriu a remoção e cancelou, sem provar alternância nem edição da hipótese. Próximo bloco inclui essas duas ações, compra parcelada, antecipação e fonte simuladas.

### 722c699 • Alterações aguardando verificação individual

A sequência do contador exige fechar a rodada anterior antes de lançar outra. Registros para conciliar com a execução 53080210699, sem antecipar aprovação.

- general-simulator/04 — Durante a edição de uma hipótese pausada faltava contexto. Agora o editor mostra o valor salvo, a condição de pausa e a variação antes de aplicar.
- general-simulator/05 — Parcelamento dependia de digitação e não discriminava juros. Acrescentei atalhos que convivem com a entrada livre, saldo por cartão e composição do custo.
- general-simulator/06 — Selecionar a fatura novamente apagava a parcela escolhida. A seleção agora é idempotente e as datas sugeridas seguem a referência.
- general-simulator/p05 — Ao editar a data dentro do mês, a nota sobre a margem não identificava o pagamento. A prévia agora exibe quantia e data juntas.
- general-simulator/07 — Escolher novamente a mesma fonte apagava a simulação em andamento. A lista mostra o valor de origem e mantém o rascunho na mesma previsão.
- general-simulator/p06 — Na edição, recuperar o valor de referência dependia de redigitação. A ação contextual repõe a quantia no rascunho sem gravar.

### 53080210699 • Evidências do lote 722c699

Inspecionei dez imagens em 320 dp e fonte 1,3. Copy-persisted mostra janeiro com R$ 1.300 e quatro limites copiados. A jornada suggestions comparou o conjunto persistido com dezembro substituindo apenas a competência, complementando planning-limits 2 sem nova contagem. Hypothesis-off mostra a margem sem a hipótese e os controles juntos. Hypothesis-paused-edit e hypothesis-edited documentam a edição sem reativação. Purchase-split e purchase-quote alcançam a opção 3× e o início do resumo. Advance-cross e advance-same mostram Óculos selecionado e as duas competências. Source-impact e source-revert permitem distinguir previsão e edição. O recorte advance-same termina no título da prévia, por isso ainda falta ver o valor e a data juntos. O teste de reposição da fonte também precisa conferir o conteúdo do campo antes de cancelar.

### 53080912801 • Compras e Coleções

O job 164370183825 passou no commit 3a4edfb com shoppingLayout e collectionLayout. As evidências desta execução são funcionais. O conector GitHub encerrou o transporte dos logs e o download via CLI retornou HTTP 403. Não foi possível examinar as capturas. A seleção de cor foi exercitada na edição, sem provar a prévia no cadastro. O teste da exclusão de coleção chegou a Produtos vinculados e cancelou, mas não conferiu a contagem. A confirmação de excluir item ainda precisa da conferência dos valores salvos. Próximo lote deve incluir essas asserções e reduzir o volume de imagens no log mantendo a suíte funcional completa. Faltam ainda a edição da compra parcelada, a prévia da antecipação e a reposição do campo de renda.

### 53083040497 • Histórico e Compras

A exportação seletiva trouxe 21 capturas das jornadas em 320 dp com fonte 1,3. Mantivemos os testes funcionais. Inspecionei shop-tools, status, detail, photo, url e delete. O campo de busca ocupa uma linha, Comprados aparece inteiro e a foto de teste tem ação secundária de remoção. O cartão anterior do carrinho ainda comprimia a contagem, alterado no lote seguinte. Collection-actions, edit, color, new e delete mostram ações separadas, quatro ícones por linha, amostra rosa selecionada, Cinema na prévia e três produtos em Áudio. Assim foi possível fechar a inspeção visual pendente no código atual sem atribuir imagens ao job anterior.

Purchase-filters, results e breakdown mostram período, recuperação do recorte vazio e ficha expandida. A composição repete o nome e total no caso de um único produto, o que deve ser tratado sem ocultar os componentes de uma compra múltipla. Quote-rate, preview, list, confirm e delete mostram preço, retorno à modalidade anterior e a condição antes das decisões. A confirmação à vista mostra parcelas zero, a corrigir. Source-revert mostra a reposição e advance-same alcança a data, mas ainda não a quantia da prévia.

### 53084735672 e 53086420897 • Revisão e pagamento

No primeiro ensaio faltava selecionar todos antes de desmarcar todos após uma seleção parcial. O erro do percentual também podia ficar fora da área visível. O segundo ensaio passou nas jornadas checkoutFlow e diagnostics. Revisei cart-partial, item, switch, record, date, advanced e diagnosis-invalid. A data ocupa uma linha completa e a ação fica acima do teclado. O aviso de percentual inválido agora aparece com o campo. Purchase-breakdown, quote-confirm, shop-links, collection-deep e advance-same confirmam as alterações anotadas na matriz.

O resultado global de 53086420897 foi falha em simulation. A imagem purchase-original mostra a entrada do editor mas não comprova a cotação, que não aparecia. Compra sem entrada reabria com 0,00 onde o parser requer valor positivo ou campo vazio. O teste também precisa distinguir preço e total quando iguais. Corrigidos em 161f334 e pendentes de verificação própria.
A execução 53088359133 passou em 161f334. Examinei purchase-original e purchase-updated, com quantia anterior, três pagamentos e entrada nula.

### Metas e Reserva · 938c9c3 · 53127348234 / 164515858004
Tema inicial, 320 × 720 dp, fonte 1,3. Conferidas as 13 cenas identificadas nas evidências. A tela de prazo acomoda as quatro escolhas. A revisão ainda repete nome e valor na lista de campos editáveis abaixo do resumo. O seletor de distribuição diferencia a exclusão do limite disponível. No histórico de metas o ritmo com dados insuficientes ocupa espaço demais antes da busca. Em Reserva o topo tem um retorno e as autonomias empilham. A confirmação de encerramento mostra os dois valores, mas os botões têm peso visual semelhante.

Próximo bloco: diferenciar a confirmação de encerramento, testar troca de alvo e os dois textos de ajuda, criar e editar a reserva com pausa, comparar o aporte habitual e o planejamento da meta, capturar a escolha de direção na meta. Experimentar resumo recolhível do ritmo, buscar por nome e data e conferir excesso na distribuição. O teste de cancelamento não comprova encerramento efetivo.

### Reserva e históricos · 53129811375 / 164523529609
Onze imagens em 320 dp, fonte 1,3. A consulta por nome e data mantém resumo do mês distinto da seleção. Conferidos ritmo, direção da meta, retirada, menu, ajuda, pausa, aumento habitual, objetivo completo e confirmação. Texto de Encerrar com contraste insuficiente no rosa e seletor da pausa parcialmente abaixo da área rolada na captura inicial. Em 53132497772 / 164531963172 a tinta é escura sobre rosa e a captura rola até a seleção antes de gravar.

### Recorrências · 53130038948 / 164524249048
Inspeção das 19 etapas de bill, income e service no tema inicial. Valor e nome cabem acima do teclado. O resumo de data exige rolagem no calendário. Rodapé limitava leitura da nota final nas cobranças. Em 53132497772 os três comprovantes mostram aviso inteiro e os controles ao mesmo tempo. Não houve validação de envio de notificações nem de pagamento real.

Próximo bloco: criar reserva em cena sem conta, editar custos essenciais, validar ajuste de planejamento na ficha da meta, testar excesso e recuperação na distribuição manual. Nas recorrências reduzir a distância entre dia e prévia, distinguir conta de receita na ação de criação e trabalhar os atalhos de edição e exclusão. Preservar o acesso a opções avançadas.

### Custos, distribuição e recorrências · bac92ca
53135098328 / 164540072303 falhou em essentialBreakdown ao retornar de médias para Manual. O seletor também correspondia a despesas manuais. As capturas confirmam a seleção anterior de Fixos e de seis meses. Na correção, o toque exige o estado de opção não selecionada. Nas três grades de vencimento apenas a legenda apareceu no limite inferior após rolar. Em e960ffa o valor passa a dividir a linha com a ação de remover. Não creditar essas etapas antes de conferir a correção. As jornadas independentes de criação da reserva, ficha da meta, distribuição e botões de criação estão indicadas separadamente no registro.

### Categoria, gráficos, despesas e vencimentos · e960ffa
CI 53137666457 / job 164548080221 aprovado. Tema inicial, 320 dp e fonte 1,3. Conferidas 16 imagens de identity, chart, essential-empty, essential-added, bill-day, income-day e service-day. Os calendários agora incluem a data inteira antes de Continuar. A seleção de transporte no anel e do dia negativo no mapa veio de interações. A última amostra de cor ficou isolada na segunda linha. O mapa mostra o valor acima da grade e exige rolar de volta para consultar dias no fim do mês. Não foi conferida a remoção de uma despesa vinculada.

Próximo bloco: distribuir as cinco amostras da categoria sem linha órfã, tornar a consulta dos dias finais acessível na própria grade e melhorar a leitura de muitas categorias em colunas. Exercitar origem vinculada, atualização e remoção de custo sem alterar a fonte. Avançar nas etapas abertas de Novo cartão e Compra no cartão. Conferir seletores de apresentação e confirmação de exclusão.

## Carteira e calendário
53140486454 comprovou o rateio de R$ 100 em três parcelas e o desfazer da compra. As evidências já estavam registradas em fe0314c. Em 53143107599, job 164565129157, revisão de 15 imagens compactas. Painéis de ciclo e cor distinguíveis, datas do monitor quebravam no espaço restante ao lado do valor. Os dois avisos de interrupção tinham a mesma ação genérica. A antecipação foi persistida, mas a reentrada falhou na linha 1018. A linha da compra trocava de sítio de composição ao sair do SwipeToDismissBox e descartava a expansão. fc53dfa fixa o estado na chave da compra, mostra o período efetivo e deixa o título usar toda a largura. Também evita chamar de parcela do mês a última parcela de um mês anterior. Teste de estorno exige restauração integral das compras e da sexta parcela, sem reexpandir a linha.

53188196542, job 164707225816, e 53189351449, job 164710874171. A reentrada sem tocar o título e o estorno passaram. Conferidos wallet-reentry, wallet-reverse, wallet-return, wallet-stop, wallet-cancel e wallet-commitments. A parcela de março de 240 passou para janeiro com 230 e voltou para março com 240. O futuro passou de 720 para 710 e retornou a 720. A segunda execução também exercitou troca de parcela sem carregar desconto da quinta para a sexta.

Nos dois lotes a suíte posterior falhou na linha 291 de FinancialScreensTest. O novo título anexava a quantidade. ef98151 separou o indicador com descrição acessível e adicionou asserção da quantidade à original. 53189351449 permitiu rever as imagens series-expanded, series-filter, series-details, series-ending e calendar-filters, calendar-opening, calendar-realized, calendar-small e calendar-week. As jornadas incluíram remoção do saldo inicial, cancelamento do encerramento de serviço e limpeza de filtro. Não inferir confirmação definitiva do encerramento nem cobertura de Hábitos com aquisições preenchidas. 50a61a1 responde ao número isolado no quadro de antecipações e ao aviso vermelho que competia com a confirmação em Assinaturas.

53192453163 / 164720715644 aprovado no código 50a61a1225e0ee74a9db7e7ee4c633097b2f0a94. Conferidos wallet-commitments, wallet-reentry, series-ending e calendar-legacy em 320 dp com fonte 1,3. O seletor real alterou Todos os cartões para Fatura legada e voltou ao estado original. A suíte de carteira encontrou o título, a quantidade acessível e Notebook. A comparação opcional com o APK oficial não foi executada.

Próximo bloco: editar receita e assinatura a partir da cobrança (fixed-center/p02 e p03), confirmar encerramento em dados descartáveis e validar reativação, conferir a edição de aparência e o estorno de realização. Avançar no menu, foto e simulador da meta e na configuração semanal. Cobrir Hábitos com aquisições preenchidas e consulta por dia e faixa. Não contar pendências como verificadas.

## Recorrências, Metas, semana, Kyu e ajustes
53195892898 mostrou a meta com a mídia sintética, o simulador e as duas situações da assinatura. Também revelou ambiguidade de ocorrência e rolagem herdada no reajuste. Em 53198821985 a composição com chave variável da rolagem falhou no descarte em três jornadas. O seletor de Cancelar era ambíguo entre os dois painéis e a última coluna da data ficava cortada. Conferidos focus-clock, focus-ledger, focus-date, focus-phrase, focus-crop, focus-switch, focus-media, focus-theme, focus-period e focus-reasons. A captura do relógio do sistema comprova os comandos, não o título atribuído pelo aplicativo.

53201941792 confirmou a grade de sete colunas e retorno do dia escolhido sem salvar, e encerrou os painéis sem falha do Compose. A prévia de 132 ainda ficava sob o teclado. CI 53205079703 / job 164760778366 aprovado em 14d23488cc343a2c315ebb5a94d8f3e5d3d05339. Conferidos focus-income, focus-service, monthly, revision, recurring, remove e appearance. Valores fixos visíveis em 320 dp com fonte 1,3. O ensaio de edição cancelou as propostas, sem comprovar a gravação dos novos valores. Assinaturas testou encerramento real a partir do mês seguinte, desfazer e reativação de outra série já encerrada no banco descartável. Nenhuma troca de tema.

Próximo bloco: conferir pendências de aparência abaixo da seleção de ícones, ajustar o rótulo de data do movimento que quebra em DD/MM/AAAA, testar gravação e releitura de correção, realização e estorno de receita com data inválida e futura. Validar excesso semanal, entrada manual de data e a hipótese de aporte extra sem gravação. Em Kyu conferir gravação e recuperação da fala e remoção confirmada de mídia sintética. Não transformar validação isolada em rodada.

### 25d1bf1 · 53208353953 · job 164771200800
Inspeção dos JPEGs compactos com tema inicial. flow-adjusted separa série e competência. flow-future mantém erro e botão inativo acima do teclado. flow-partial mostra o rótulo da prévia, mas o número exige rolagem. flow-edit e flow-reverse mostram edição e histórico de 150 com estorno disponível. flow-week discrimina ambas as despesas. appearance e flow-color mostram ícones, seleção e amostra. flow-recover mostra recuperação acima de Salvar expressão. Ainda falta comprovar diferença numa segunda edição mensal, prévia de substituição e aviso da fala pendente.

### 61f687f · 53248557187 · job 164900240811
Falha isolada em kyuControls ao alcançar Confiante. focus-phrase enquadrou mídia com teclado aberto, portanto não comprova o aspecto do aviso. As asserções de bloqueio e aviso passaram antes da falha. goalControls e goalBudget passaram. goal-curves distingue as duas linhas e indica um mês antes. goal-proposal mostra 450 vigentes e 475 propostos, goal-saved reabre com 475 e 1.850 guardados. goal-difference mostra o botão com 500 acima do teclado. incomeSettlement passou. flow-change mostra 675 para 700 com diferença 25. flow-balance mostra saldo 525 acima da ação de 150, flow-reverse tem apenas um registro substituído.

### 8afb8b5 · 53251321430 · job 164909071880
detailReading passou. entry-invalid mostra mensagem vermelha e Selecionar indisponível com teclado à vista. entry-january mostra terça 05/01/2027 na nova grade. O teste kyuControls saiu do estado vazio, mas não isolou a linha da fala do termo pesquisado na linha 912. Edição e retorno ao seletor aguardam prova.

### 2a8f6a1 e a45db12 · 53254307623 e 53254662424 aprovados
Inspeção do job 164919648980, tema inicial, 320 dp e fonte 1,3. focus-phrase mostra o aviso e o bloqueio. phrase-edit mostra resultado 61 ainda editável depois da mudança do texto. focus-switch e flow-recover confirmam a volta às ações. ledger-options e ledger-fields mostram a descrição reaberta, categoria e ação de data. ledger-division e ledger-plan mostram a primeira parcela e os vencimentos. O preenchimento da opção selecionada ficou parecido com o das demais. Próximo lote deve acrescentar marca explícita e diferenciar o resumo de parcelas por ordem de vencimento.

Pendências específicas. Conferir exclusão do grupo partindo do editor e cancelamento sem alteração. Em ContasAlfaApp o editor existente recebe lista vazia de cartões quando o id é diferente de zero. Para zero o app abre TransactionRegistration. Assim transactions/p03 só foi localizado como componente legado em teste isolado. Não creditar como percurso do app nem habilitar troca de cartão de uma compra existente por alteração visual. Manter a unidade na matriz até resolver o alcance. Depois continuar histórico, retenção e restauração de backup em base descartável.

### fe93b0a · 53257435409 · job 164928438287
A execução falhou em legacyChoice no localizador de cartão. Os demais cenários passaram. Em 320 dp e fonte 1,3, ledger-selected marca 3x e ledger-plan preserva a ordem de distribuição do centavo. group-delete mostra 3 parcelas, primeiro vencimento e total R$ 100,00. O teste monta o editor com o grupo lido de Room e cancela, sem excluir. backup-alerts separa três falhas, backup-invalid exibe 100 integral e backup-count mostra 6. O rótulo do campo de quantidade quebra em duas linhas. backup-summary e backup-replace conferem o painel após leitura de ZIP. Não houve acesso ao seletor de arquivos do Android, execução do agendador ou restauração destrutiva.

### 6ee9156 · 53260322151 · job 164937648258 aprovado
Tema inicial, 320 dp e fonte 1,3. home-profiles e home-menu mostram os quatro perfis com o mesmo vocabulário. home-now e home-projected mostram o mesmo enquadramento, sem prova visual do fim da projeção. kyu-panel e kyu-hidden mostram ambas as chaves e a prévia antes do catálogo. tools-hidden oculta o saldo e tools-search encontra Cartões. A Reserva já era omitida por ContasAlfaApp quando os valores ficavam ocultos. Não foi atribuída melhoria de privacidade.

legacy-current demonstra apenas PurchaseCardChoice. O aplicativo usa TransactionRegistration na criação e envia lista vazia ao editar um lançamento existente. A seleção manual no componente não autoriza mover um lançamento para outra fatura. ledgerRevision verifica o campo de vencimento manual na rota de edição. A falha anterior foi de localização no cenário com editor aninhado, sem prova da causa raiz.

Próximo bloco: conferir o menu com saldo e percentual visíveis, melhorar altura e contraste dos grupos, revisar campo de retenção estreito e executar cancelamento de edição de produto, estorno de aquisição e arquivo de meta elegível. Manter separadas as provas por componente e as jornadas pelo aplicativo.

### Compras vinculadas, arquivo de metas e retenção · 0d25a79
CI 53302594683, job 165071569476 aprovado. Inspeção a 320 dp e fonte 1,3, tema de inicialização. edit-product, edit-discard, reversal-detail, reversal-review, archive-menu, archive-review, backup-count e backup-replace conferidos. A confirmação de estorno distingue os custos individuais e o total e deixa cancelar antes de movimentar o saldo. O saldo zero e o aporte da meta ocupam níveis distintos. O campo de retenção não quebra mais o rótulo.

Prova funcional complementar sem crédito adicional de melhoria. backupReview leu ZIP sintético e ligou RestoreReview ao repositório real no pacote descartável. Cancelar não alterou o extrato. Mesclar manteve o lançamento extra sem duplicar o original. Substituir recuperou o extrato inicial. Não cobre seletor externo, mídia, falha de restauração ou todas as tabelas. O seletor legado de cartões segue com prova apenas isolada.

408 implementadas, 398 verificadas em 276 das 283 unidades. Próximo bloco: no editor de produto estreito, resolver a segmentação assimétrica 2+1 de prioridade e status que deixa a terceira opção parcialmente fora da janela inicial rolável. Conferir seleção e gravação ao reabrir. Em seguida trabalhar compartilhamento indisponível, pagamentos e estornos de cartão e seleção de categorias em novo limite e lançamento. Incluir aquisição sem lançamento, vínculo alterado durante revisão e tentativa de arquivar com saldo positivo.

### Seletores e conferência de operações · 74701cb e a357648
CI 53305783621 falhou somente em freeCategory porque a categoria também aparece na linha editável. Separadas as asserções de resumo e edição, CI 53309150771 aprovado (job 165092142498). Conferência em 320 dp com fonte 1,3 no tema inicial. edit-product e edit-status demonstram a correção do recorte. card-reverse e income-reverse distinguem data, competência e valor. Cancelamento verificado no cartão, execução em receita recorrente. Não foi simulado estorno simultâneo. Dois novos diálogos inventariados, um para cada família. Em share o aviso de cópia do sistema cobre parte do rodapé, a prévia é legível. Teste isolado da recuperação sem provocar falha real do Android.

category-free, category-review e category-saved comprovam o campo antes das sugestões, limpeza única, revisão e recibo. limit-draft e limit-advanced mostram o rascunho transportado, mas o editor avançado ainda exibe chips em faixa horizontal parcialmente cortada. Próximo bloco: trocar a faixa por opções adaptativas, eliminar repetição de tipo no recibo sem nome, abrir Visão mensal e Registros do plano pelo fluxo real e exercitar a confirmação Voltar aos registros. 417 implementadas e 411 verificadas em 282 de 285 unidades.

### Limites, planejamento e análise · 726da8c e 95020ef
CI 53313406521 passou nas novas jornadas de limites, plano, classificação e análise, mas falhou ao procurar Ajustar fonte oficial depois de tocar Abrir. A referência assíncrona adicionava o gráfico acima das ações, alterando a posição do botão. É uma condição concreta de deslocamento. O log da primeira execução não permite atribuir a causa exclusiva. A segunda manteve a suíte, mudou o gráfico para depois dos cenários e verificou a abertura do cenário certo antes de editar. CI 53316383545 aprovado no código 95020ef, incluindo testes unitários e emulador offline.

Inspeção a 320 dp, fonte 1,3 e tema inicial. limit-advanced mostra as oito opções por inteiro. limit-icon confirma seleção de Transporte em novo limite, sem perder 220. A edição de limite existente ainda requer abrir a grade nessa tela antes de creditar a segunda rodada. overview-rank separa 17% individuais de 61% acumulados. overview-ring e category-selection comprovam seleção e participação legível. plan-return compara margens e os testes confirmam a competência isolada. plan-savings e plan-over mostram restante e excedente. category-review e category-saved deixam de duplicar o título em gasto sem nome. scenario-open, scenario-active, source-impact e source-revert mostram abertura, base do cenário, edição e cancelamento. Nenhum teste de assinatura ou distribuição neste lote.

429 implementadas e 425 verificadas. Cada unidade possui ao menos uma evidência registrada, com os limites das provas isoladas já descritos. Nenhuma atingiu as 15. Próximo bloco: distinguir horizonte contratado no cenário e quantidade de meses disponíveis na base (12 e 6 nas capturas), conferir ícone na edição efetiva de limite com salvamento e releitura, completar evidência individual de Início, Backup e Projeção, incluindo controles abaixo da dobra e legenda de valores na Saúde do orçamento.
