# Estado do redesign do Arcanum

> Arquivo histórico integral do WORK-STATE até `f47e87d`. Checkpoints, pendências e instruções abaixo descrevem seus respectivos momentos. A retomada vigente está no [WORK-STATE](WORK-STATE.md).

## Projeções M10

`67d660f` introduziu o corredor expansível e transferiu o percentual de comprometimento para o domínio. `a60a2c2` trouxe a agenda individual de parcelas. `0134074` permitiu sobrescrever cinco fontes de uma competência em memória. `cb57f1e` adicionou a economia de Metas e Reserva a partir de saldos reais, condicionada à margem disponível após o plano mensal. `d0241ac` cobre em testes unitários o isolamento das premissas e parcelas que continuam além do recorte. [CI cumulativo 48902051056](https://github.com/User-Hell/Contas-Alfa/actions/runs/48902051056).

Compilação, unitários e 128/128 instrumentados aprovados no [CI 48902051056](https://github.com/User-Hell/Contas-Alfa/actions/runs/48902051056).

Comparação com captura Android dos novos subfluxos e aceite visual seguem em aberto. A projeção de economia trata os aportes das contas como hipóteses adicionais ao plano mensal, sem modificar registros.

## Reconstrução com as capturas renderizadas da REV2

- O bloco retomou `3752f78` (133 unitários e 128/128 instrumentados confirmados pela supervisão). As capturas PNG passaram a permitir a comparação local direta com a REV2. O pacote 93 manteve precedência.
- Em `75cf829` e `93b03a9`, as alterações cobriram M02–M08. O [CI 48861480615](https://github.com/User-Hell/Contas-Alfa/actions/runs/48861480615) falhou em um dos 128 instrumentados após a revisão de Compras incorporar o valor ao rótulo do botão. `baa5d1e` separou o valor do rótulo. O [CI 48863822232](https://github.com/User-Hell/Contas-Alfa/actions/runs/48863822232) passou. A captura do Extrato revelou o ano repetido. `ffe847e` corrigiu a duplicidade, recompôs a central de Análises e passou 128/128 no [CI 48864321472](https://github.com/User-Hell/Contas-Alfa/actions/runs/48864321472).
- `e92f246` introduziu Sankey, degraus e comprometimento de renda, além da grade de pressão do Simulador. Passou 128/128 no [CI 48893459871](https://github.com/User-Hell/Contas-Alfa/actions/runs/48893459871). `230d26d`, `70fe799`, `3dc8d47` e `9dbbf89` ampliaram M11–M14 e M01. Calendário e Fixos passaram com 128/128 nos CIs 48893786326 e 48894056778. O teste de Projeções passou a percorrer a seleção de um destino no Sankey.
- A comparação em 320 × 640 identificou quebra do saldo na Reserva e cabeçalhos repetidos de Projeções. A correção cumulativa está em `02c3c4f` com [CI 48895116894](https://github.com/User-Hell/Contas-Alfa/actions/runs/48895116894). Os subfluxos e testes visuais restantes constam da matriz. Nenhuma distribuição foi disparada.
- O CI 48894463323 registrou 127/128. A nova verificação do Sankey passou até a seleção e o percentual, mas a troca para seis meses, feita depois de rolar, não mostrou o estado esperado. `8ce8187` verifica os horizontes enquanto a faixa está visível e preserva a seleção e o percentual do Sankey no mesmo teste. O [CI 48896267280](https://github.com/User-Hell/Contas-Alfa/actions/runs/48896267280) aprovou a compilação, os unitários e os 128/128 instrumentados no checkpoint `8ce8187`.

## Consolidação de 11/12/2026

- Entre `925bf5b` e `f3554ea` entraram os blocos de Cartões (`3700952`), Limites e navegação (`8cf1932`), Metas e Reserva (`3a2c744`), Compras (`670b160`) e Calendário (`7bfb2bc`). A branch passou a declarar Room 29, com migração 28→29 e JSON versionado. ZIP v2 e cenários v8 permanecem registrados.
- O [CI 47692530669](https://github.com/User-Hell/Contas-Alfa/actions/runs/47692530669) aprovou compilação e unitários e terminou em 122/123 instrumentados. `goalsAndEmergencyCoverageUseSeparateBalances` encontrou dois nós com o texto “3 meses”. Em `ee934a4`, o teste passou a usar as tags dos dois indicadores e a conferir os mesmos valores após a rolagem.
- [CI 48715191714](https://github.com/User-Hell/Contas-Alfa/actions/runs/48715191714) aprovou a compilação, os unitários e 123/123 instrumentados na primeira execução. As novas composições continuam com aceite visual em aberto.

- `7ccd1cb` reforçou o teste existente da barreira de escrita de D10. A referência oficial, o orçamento, o razão, os limiares e o armazenamento são verificados durante o ciclo do cenário, incluindo antes e depois de mesclar ou substituir pelo backup. [CI 48717262150](https://github.com/User-Hell/Contas-Alfa/actions/runs/48717262150) aprovou 123/123 instrumentados na primeira execução.

## Redesign após `1556c43`

O bloco REV2 em `76bbeae` recompõe a central de Análises e separa seus modos, reorganiza a lista e a criação de cenários, introduz o gráfico de margem previsto em Projeções, separa superfícies de Backup e agrupa Ajustes, Fixos e Assinaturas. [CI 48720373762](https://github.com/User-Hell/Contas-Alfa/actions/runs/48720373762) aprovou a compilação, os unitários e 123/123 instrumentados na primeira execução. O aceite visual e a cobertura integral dos subfluxos permanecem abertos.

No commit intermediário `f4e473e`, o [CI 48720281219](https://github.com/User-Hell/Contas-Alfa/actions/runs/48720281219) aprovou a compilação e os unitários, mas o emulador encerrou antes de rodar os testes por falta de espaço para a partição de dados.

## Complementos do Preview 2

Assinaturas `859e3e1` ganhou barra proporcional, legenda e lista integrada. Fixos mostra quantidade ativa e custo mensal equivalente. Aparência `7fbff60` edita as duas variantes no modo Sistema. Home `606f3ba` compartilha a grade responsiva entre o editor e a tela principal. A captura de Assinaturas no [CI 48722824425](https://github.com/User-Hell/Contas-Alfa/actions/runs/48722824425) mostrou o resumo, a barra, a legenda, o filtro e o início da lista em 320 × 640, com um serviço ativo. Faltam o confronto com vários serviços e cobrança próxima, outras configurações de tela e a revisão dos fluxos restantes antes de declarar o Preview 2 pronto.

O [CI 48723002451](https://github.com/User-Hell/Contas-Alfa/actions/runs/48723002451) executou 125 instrumentados e registrou 1 falha no teste novo de Aparência ao confirmar a folha. `1385507` passou a rolar até o botão e verificar sua visibilidade antes de tocar. [CI 48724268618](https://github.com/User-Hell/Contas-Alfa/actions/runs/48724268618) aprovou compilação, unitários e 125/125 instrumentados em `1385507`.

## Build e distribuição do Preview 2

O checkpoint `b28d624` passou na compilação, nos unitários e nos 125/125 instrumentados. O [CI 48727379473](https://github.com/User-Hell/Contas-Alfa/actions/runs/48727379473) gerou, verificou e instalou o Preview 2 (`br.com.contasalfa.preview`, `0.19.0-preview.2`). A entrega falhou na etapa Upload Preview 2 por cota de artefatos do GitHub Actions. O build é isolado e usa chave temporária de CI. A cobertura de Assinaturas compara dois serviços ativos e distingue o custo da legenda do valor da cobrança. As tentativas [48726673644](https://github.com/User-Hell/Contas-Alfa/actions/runs/48726673644) e [48726749024](https://github.com/User-Hell/Contas-Alfa/actions/runs/48726749024) falharam na compilação por acesso a campo ausente no modelo de assinatura, retirado no checkpoint aprovado.

## Reconstrução após a rejeição do Preview 2

O mantenedor rejeitou a fidelidade visual do Preview 2 e determinou a reconstrução das composições pela especificação 93 e pela REV2. `0e2bc3b` recompôs os acessos de Ajustes e separou Backup de Dados e aplicativo. `51054cc` introduziu o horizonte tracejado em Projeções e `70656c7` adicionou minigráficos aos quatro indicadores de Análises. Em `3067f4d`, a captura Android escura em 320 × 640 mostrou a correção do resumo verde e das duas ações de Backup e das colunas positivas verdes em Projeções. As capturas também mostram que a densidade ainda diverge: a automação fica abaixo da primeira tela, falta o botão de voltar da referência e o cabeçalho de Projeções repete o título. Faltam os estados preenchidos de Backup, os subfluxos completos de Ajustes e os gráficos restantes de M09/M10. O [CI 48846740066](https://github.com/User-Hell/Contas-Alfa/actions/runs/48846740066) aprovou 127/127 instrumentados. O bloco não recebeu aceite visual integral.

## Retomada a partir de a67c2f4

- **Cartões e Compras** · `07c67b6`, `b20bf80`, `367a3c1`: antecipar e estornar uma parcela atualiza o componente vinculado e o checkout no mesmo commit Room. Os valores originais permanecem no histórico. O custo atual é reconciliado em centavos entre produtos, inclusive após remapeamento. A proteção de pagamentos e ajustes é mantida. A leitura de históricos legados sem ID de produto foi restabelecida.
- **D10** · `99ac144` e `b20bf80`: referências anteriores permanecem consultáveis e podem ser aplicadas como nova revisão. As hipóteses por ocorrência ajustam receitas previstas e elevam compromissos sem apagar valores confirmados. A troca de origem orçada pausa a hipótese até edição ou reativação da referência compatível. O backup de cenários v6 mantém leitura de v1–v5. Seguem abertas as fontes remanescentes, a vigência por fonte e a prova de invariância ampliada.
- **Limites e D09** · `9b5a3da` e `a3f1e78`: observação independente da tela, com rotina periódica. Limites reutiliza a referência anterior se valor, início da competência e limiar são compatíveis. Sem referência anterior, estabelece a linha de base. A rotina D09 registra diagnósticos de competências encerradas no histórico. Permanecem a validação da entrega em Android, demais regras e estados de diagnóstico.
- **Planejar, Fixos e Reserva** · `2370b44`, `a744c5e` e `c33fc86`: carrossel de objetivos, atalhos e menu de Limites, categoria e início explícito no cadastro de Fixos, médias essenciais de categoria em janelas de 3, 6 e 12 competências fechadas. A média divide somente pelas competências com movimentação; a fonte exclui pagamentos gerenciados e lançamentos de grupos de crédito. O valor confirmado pode ser ajustado. Restam periodicidades e editores de Fixos, origem parcelada da Reserva e histórico de custo.
- **Calendário** · `658cbb9`: categoria gravada no checkout, composição diária de Hábitos e filtro durável incluído no backup. Registros sem categoria confirmada permanecem em Sem categoria. Restam o saldo de referência e os filtros e acessos restantes.
- **D12** · `ba8c9f3`: frequência diária, semanal ou mensal, retenção dos arquivos automáticos cuja pasta, URI e nome foram registrados pelo aplicativo, histórico local e diagnóstico SQLite. O ZIP é validado antes de remover cópias antigas. Cópias anteriores sem registro de propriedade são preservadas. Pendem testes em SAF com revogação, interrupção, retenção real e aceite visual.

O benchmark anterior de D09 mediu consulta e agregação sobre Room **em memória**. Os valores de heap são observações pontuais do processo no emulador. Tela completa, Room persistente, cenários fria/quente e perfil de memória continuam abertos.

O [CI consolidado 47263174236](https://github.com/User-Hell/Contas-Alfa/actions/runs/47263174236) em `a3f1e78` aprovou compilação, testes unitários e **104/104 instrumentados**. A regressão do histórico sem ID apareceu no [CI 47261112407](https://github.com/User-Hell/Contas-Alfa/actions/runs/47261112407), junto com a intermitência de visibilidade no histórico da navegação. O caso legado voltou a passar em `367a3c1` no [CI 47262477700](https://github.com/User-Hell/Contas-Alfa/actions/runs/47262477700), com 102/102. O [CI 47262634778](https://github.com/User-Hell/Contas-Alfa/actions/runs/47262634778) aprovou 103/103 no checkpoint de Fixos. O histórico de intermitência de navegação permanece aberto.

A [matriz de critérios](G1-MATRIZ.md) mantém implementação e aceite em colunas distintas. Os portões do pacote 93 e §16.13 seguem abertos.

## Retomada a partir de e633d18

- **Fixos** · `3a7eecd`: central de Assinaturas sobre a recorrência de Fixos, com classificação, equivalentes mensal e anual, próxima cobrança e gestão. Encerramento e retomada preservam as baixas. Restam os editores previstos no caderno.
- **Cartões** · `129cc51` e `194a7c6`: antecipação real de parcela com desconto opcional e estorno. Origem e destino são protegidos quando há pagamentos ou ajustes registrados. A antecipação altera a distribuição entre faturas e preserva o razão até o pagamento. A efetivação para componentes vinculados a Compras depende da atualização atômica dos registros de checkout de §16.13.
- **D10** · `427307c`: antecipação isolada por parcela da fatura oficial congelada. Bloqueia a combinação com outra antecipação da mesma parcela ou da fatura inteira. Backup v5 lê v1–v5. O teste cobre reabertura e preservação dos registros e preferências do fixture. Permanecem as hipóteses por outras fontes, revisões versionadas e invariância ampliada.
- **Limites** · `a3a1598` e `194a7c6`: aviso no cruzamento do limiar configurado e em 100%, com deduplicação por categoria e competência e reinicialização da observação na restauração. Restam validação do dispositivo e menu da grade.
- **Calendário, Reserva e backup** · `ad9f190` e `6dee8af`: filtros por fixo, fatura e parcela, com teste de reconciliação da composição diária e trajetória total explícita. Backup exercita restauração e mesclagem repetida da despesa essencial vinculada, inclusive com a fonte indisponível, e ida e volta de uma antecipação real antes do pagamento. Restam saldo de referência em mais períodos, Hábitos e fontes essenciais adicionais.
- **D09** · `ad9f190` e `e1876e5`: arquivo local da primeira evidência por regra, competência e início configurado, com restauração e mesclagem idempotente. Outras regras e evolução dos diagnósticos seguem abertas. O benchmark Android usa dados sintéticos offline, consulta o razão em Room em memória e calcula Análises cinco vezes por volume. Os tempos excluem a preparação dos dados e a renderização da tela. O heap é do processo ao final de cada volume.

| Registros | Consulta do razão (ms) | Cálculo de Análises (ms) | Heap do processo (MiB) |
|---:|---:|---:|---:|
| 1.000 | 9–18 | 6–6 | 12 |
| 10.000 | 38–89 | 9–24 | 8 |
| 100.000 | 617–669 | 85–111 | 36 |

O [CI consolidado 47254360115](https://github.com/User-Hell/Contas-Alfa/actions/runs/47254360115), em `194a7c6`, aprovou compilação, unitários e **99/99 instrumentados**. O [CI 47254189742](https://github.com/User-Hell/Contas-Alfa/actions/runs/47254189742), em `e1876e5`, também aprovou 99/99. O intermediário [47253905241](https://github.com/User-Hell/Contas-Alfa/actions/runs/47253905241) falhou em dois testes de migração por registrarem o caminho somente até a v24. Após registrar v25 e v26 nessas montagens de teste, o [CI 47253997146](https://github.com/User-Hell/Contas-Alfa/actions/runs/47253997146) aprovou 98/98. As migrações preservam os dados existentes.

O [estado dos critérios](G1-MATRIZ.md) separa implementação pendente, verificação e aceite visual. Os portões do pacote 93 e §16.13 permanecem abertos.

## Retomada inicial da G1

Base conferida em `99c97bb`. Os CIs [47131888647](https://github.com/User-Hell/Contas-Alfa/actions/runs/47131888647), [47132050238](https://github.com/User-Hell/Contas-Alfa/actions/runs/47132050238) e [47136246939](https://github.com/User-Hell/Contas-Alfa/actions/runs/47136246939) aprovaram compilação, unitários e 75/75 instrumentados, confirmados pelos logs. O segundo ficou verde na segunda tentativa após o timeout de navegação registrado abaixo. O pacote 93 foi recuperado e conferido pelo SHA-256 da supervisão. D01–D12 e §16.13 seguem vigentes.

- D09: filtros e evidências de diagnósticos por competência encerrada, considerando lacunas. Agregação mensal fora da thread da interface. Pendem histórico, sensibilidade, visualizações e medição 1k/10k/100k.
- Calendário: o modo Fluxo mostra degraus do razão realizado e sincroniza seleção no gráfico e na grade. Hábitos, projeção diária, concentração, filtros persistentes e seletor aprovado seguem abertos.
- D10: hipóteses pontuais ou mensais, fim inclusivo ou sem fim, edição e ativação, alerta de divergência da referência e comparação em referências equivalentes. Os testes novos cobrem recorrência cruzando o ano, cópia independente, reabertura, nova referência, desativação, renomeação, exclusão e bases incompatíveis. Pendem hipóteses por fonte, compra/parcelas, corredor, versionamento e invariância integral sobre os dados oficiais, notificações e Kyu.
- Reserva: as fontes elegíveis hoje são fixos de despesa recorrentes na competência e sem parcelas. A origem admite intervalos mensais a anuais, mas a vinculação usa o valor previsto integral da ocorrência e mantém o último valor salvo fora do recorte até atualização explícita. Consolidar com o contrato D06 como periodicidades distintas entram no custo mensal antes de alterar autonomia ou recomposição.
- Backup: o teste de despesas essenciais cobre itens manuais e total em substituição. Falta fixture de vínculo por `fixedId` em substituição e mesclagem repetida, incluindo fonte indisponível. A mesclagem de Compras já exercita remapeamento de produto ligado a coleção e Meta, com repetição idempotente. Preservar a separação financeira dos vínculos.
- A [matriz de aceite por módulo](G1-MATRIZ.md) distingue implementação, testes, aceite e pendências. As regressões de navegação, privacidade, rolagem da Home, Planejamento e ficha de produto permanecem sob acompanhamento.

O [CI consolidado 47147494299](https://github.com/User-Hell/Contas-Alfa/actions/runs/47147494299) em `6d6cbc9` aprovou compilação, testes unitários e 76/76 instrumentados na primeira tentativa. O novo teste de gestão de cenários executou com sucesso. O [CI incremental 47146385651](https://github.com/User-Hell/Contas-Alfa/actions/runs/47146385651) também aprovou compilação, unitários e 76/76 instrumentados em `53bd4da`. Nesta retomada não houve recorrência da falha de navegação. O histórico da intermitência permanece aberto. Sem merge ou publicação.

## Recuperação das entregas locais

- O [CI 47151885830](https://github.com/User-Hell/Contas-Alfa/actions/runs/47151885830), em `e13e07f`, aprovou unitários, compilação e 76/77 instrumentados. A falha ocorreu em `PurchaseSimulatorScreenTest.savedQuoteCanBeComparedWithoutChangingTheLedger`, que buscou “Simular compra” antes da emissão da lista. Em `ed7a595`, o teste aguarda o marcador de lista carregada. O [CI 47155055024](https://github.com/User-Hell/Contas-Alfa/actions/runs/47155055024) aprovou compilação, unitários e 77/77 instrumentados, incluindo backup de cenários e navegação da simulação de compra.
- Recuperados os três lotes da sessão interrompida. D09 integra mapa diário e comparação por categoria entre competências encerradas, com abertura do Extrato contextual. Calendário integra Hábitos, Projeções, seletor 2×2 e concentração de valores em aberto. Compras valida exposição agregada no checkout e amplia os casos instrumentados de §16.13.
- A compilação e a execução dos novos casos dependem do CI deste checkpoint. Permanecem abertos os critérios visuais, a escala de D09, a trajetória projetada no Calendário, os cenários pendentes de §16.13 e as hipóteses estruturadas, gráficos e invariância ampliada de D10.

## Validação de c3b5daf e avanço D07

- [CI 47189883573](https://github.com/User-Hell/Contas-Alfa/actions/runs/47189883573) e [CI 47190171296](https://github.com/User-Hell/Contas-Alfa/actions/runs/47190171296) aprovaram compilação, unitários e 82/82 instrumentados.
- D07: recalcula cotação e residual na troca ou remoção de cartão, mostra faturas e vencimentos e avisa quando a fatura já possui pagamento. Mantém limite disponível atual para compra retroativa, com competência do cartão calculada na data informada. O contrato aprovado exige limite por cartão e fechamento histórico, sem definir reconstrução de limite histórico.
- D07: a revisão por loja ou outro filtro preserva os demais itens do carrinho. Rascunhos de recorte usam uma chave própria, remapeada em mesclagem.
- O resumo contextual passa a usar o custo efetivo dos produtos confirmados em checkout, incluindo juros rateados uma vez. O cálculo é organizacional. Evidências em [G1-COMPRAS-D07](G1-COMPRAS-D07.md).

- Os CIs [47194565425](https://github.com/User-Hell/Contas-Alfa/actions/runs/47194565425) e [47194865122](https://github.com/User-Hell/Contas-Alfa/actions/runs/47194865122) passaram em unitários e compilação. Instrumentação em 83/85 e 85/86, respectivamente. O teste novo do editor tentava inicializar uma Activity ausente no manifesto. Passou a usar a MainActivity com conteúdo isolado. A falha adicional no primeiro CI foi em `AppNavigationTest`, com `SnapshotStateObserver` indicando acesso de threads diferentes. A execução seguinte passou nesse teste. A causa da intermitência de navegação segue aberta.

- O [CI 47195173552](https://github.com/User-Hell/Contas-Alfa/actions/runs/47195173552) aprovou 86/87 instrumentados em `1b7e571`. A falha foi a mesma Activity ausente no teste novo. O [CI 47196666664](https://github.com/User-Hell/Contas-Alfa/actions/runs/47196666664) aprovou compilação, unitários e 87/87 instrumentados após a correção, em `2e4d182`. Inclui troca e remoção de cartões, crédito de compra retroativa, orçamento da competência, custo contextual, teto de Meta e rascunho de recorte. Esta atualização documental aponta para esse SHA de código.

## D10, D09 e Calendário após o checkpoint de Compras

- D10: seleção temporal no gráfico, diferença mensal ou acumulada, contribuições por hipótese e pressão sobre o orçamento. D09: histórico calculado a partir das competências encerradas disponíveis, com evidência e filtros existentes. Calendário: filtros de receitas e vencimentos, seleção sincronizada e link para a Agenda.
- O [CI 47199833572](https://github.com/User-Hell/Contas-Alfa/actions/runs/47199833572) aprovou compilação, unitários e 87/87 instrumentados em `37c85f4`. A falha de compilação de [47198829514](https://github.com/User-Hell/Contas-Alfa/actions/runs/47198829514) foi corrigida nesse SHA.
- O histórico de Análises é derivado do recorte consultado. Persistência e sensibilidade permanecem abertas. Projeções no Calendário continuam representando compromissos em aberto, sem calcular saldo inicial. O Simulador continua com hipóteses genéricas de margem. Permanecem abertos os contratos por fonte, aquisição e antecipação e a invariância ampliada. Os testes novos desses três módulos são de domínio. A validação visual permanece aberta.

## Implementação estrutural após 2165f02

- `ff522f8` · D10. Aquisição isolada à vista, no crédito ou combinada. Reutiliza cotação em centavos, fechamento e vencimento. Congela termos dos cartões e separa margem do limite capturado por compra. Compara três datas pelo intervalo completo do pagamento, com referência de até 24 competências, gráfico principal de 12 e ausência explícita quando falta base. Backup de cenários v2 lê v1. O teste de ida e volta preserva cenários, registros oficiais e preferências do fixture.
- `d5c2fb7` · Calendário. Trajetória em degraus parte do realizado observado da competência atual, com reservas descontadas, e soma receitas previstas menos obrigações restantes por dia. Vencidos sem nova data e eventos sem dia são informados fora da trajetória. Parcelas já em fatura e liquidações ficam fora da soma projetada. Histórico e competências futuras sem base fornecem apenas concentração.
- `3d7d658` · D09. Sensibilidade de crescimento com limiar absoluto, relativo e número de competências consecutivas, em preferência local com backup. Regras anteriores de déficit e recuperação permanecem. Lacunas continuam interrompendo a evidência.
- `f8dae0f` · Fixos. Histórico anual de realizações pela data paga/recebida, com filtro por identidade, despesa ou receita, média por meses com movimentos, gráfico, detalhe mensal e Extrato. O teste cobre liquidação parcial entre anos, receitas e estorno.
- Validação. [47206824183](https://github.com/User-Hell/Contas-Alfa/actions/runs/47206824183) e [47207567441](https://github.com/User-Hell/Contas-Alfa/actions/runs/47207567441) passaram com 87/87. [47207179035](https://github.com/User-Hell/Contas-Alfa/actions/runs/47207179035) teve 86/87 por falha de visibilidade da ação do Histórico em `AppNavigationTest`. [47208043568](https://github.com/User-Hell/Contas-Alfa/actions/runs/47208043568) passou em compilação, unitários e 88/88 instrumentados na segunda tentativa em `f8dae0f`; a primeira teve 87/88 após `SnapshotStateObserver` reportar acesso em threads diferentes em `AppNavigationTest`. A intermitência permanece aberta.
- Pendências. D10 ainda precisa de hipóteses por fontes oficiais e antecipação, comparação gráfica e invariância ampliada. Calendário ainda precisa de filtros duráveis e verificação de interação. D09 ainda precisa de histórico durável, novas regras e medições de escala. Fixos ainda precisa de Assinaturas, expansão e editores. Aceites visuais e demais módulos mantêm suas pendências.

## Próximo checkpoint após 4916662

- D10. Novos cenários congelam o início configurado, agrupam recebimentos e saídas por data efetiva e vencimentos por data prevista. A atualização da base é explícita. Cenários v1/v2 mantêm a interpretação legada até atualizar. Backup v4 preserva a competência, os termos das compras e as faturas selecionadas.
- D10/Cartões. Antecipação de fatura em aberto desloca o saldo entre competências uma vez. Ao atualizar a base, uma fatura alterada, quitada ou indisponível deixa de afetar o cenário. Continua pendente a antecipação por parcela específica e o conjunto de hipóteses por outras fontes oficiais.
- Reserva/Fixos. Contas ativas são elegíveis mesmo sem cobrança na competência selecionada. O equivalente mensal é arredondado ao centavo. Vínculos existentes mantêm o valor salvo até a atualização explícita. O fluxo oficial de Fixos continua usando o valor integral na cobrança. Assinaturas e editores de Fixos permanecem em aberto.
- Planejar/Limites. Acúmulo e realizado usam a competência configurada, com reconciliação após correção e exclusão retroativas. A grade oferece ordem por nome, saldo restante ou uso. Cores, alertas e demais editores ainda pendentes.
- Cartões. Resumo de faturas e exposição por cartão, com ordenação e atalho. O excesso de um cartão não consome o limite disponível de outro. Meta ganha pausa, reativação e arquivamento no detalhe, com validação transacional de estado e saldo. Permanecem os demais editores de Metas e Reserva e os testes visuais.
- [CI 47223358811](https://github.com/User-Hell/Contas-Alfa/actions/runs/47223358811) aprovou compilação, unitários e 90/90 instrumentados em `0307e8f`. Os CIs 47222028463 e 47222306974 aprovaram os dois incrementos iniciais de D10. Os intermediários após integração de Reserva e Metas apontaram a importação de `onStart` e a assinatura da ação de Meta; ambos foram corrigidos e estão incluídos no CI consolidado. A intermitência histórica de navegação do Compose permanece aberta.

## Avanço após 6eed9d9

- Reserva. A autorização de aportes consulta a preferência de início do mês e o mesmo recorte do orçamento exibido. A operação continua idempotente e transacional. Caso Android cobre entrada na véspera da competência, aporte no limite e recusa após consumir o saldo.
- Planejar. O editor tem rota própria, prévia de margem e total planejado e acesso a receitas, fixos, cartões, limites e metas. Ajustar a meta mensal preserva o valor já guardado e os lançamentos. Os compromissos continuam com seus editores originais.
- Cartões e Fixos. Confirmação prévia de cancelamento ou encerramento de parcelas, com parcelas protegidas exibidas. Teste Android confere prévia, gravação, desfazer e Extrato. Fixos ganhou expansão com previsto, realizado, saldo e acesso ao gerenciamento.
- Metas e Reserva. Editores específicos para prazo e aporte de Meta, objetivo e cobertura da Reserva, aporte habitual e recomposição. Zero na recomposição pausa a contribuição temporária; vazio volta ao aporte habitual.
- Limites e Calendário. Cor e limiar de aviso visual por categoria e filtro de Projeções persistem e entram no backup, com restauração instrumentada. Limiar visual não agenda notificações.
- D09 e D10. Erosão de margem compara resultado sobre receita em três competências encerradas com margem positiva. Comparação em base equivalente usa gráfico mensal/acumulado e seleção do mês. Permanecem em aberto histórico durável, medições de escala, outras fontes de hipóteses, antecipação por parcela e invariância ampliada.
- [CI 47247553397](https://github.com/User-Hell/Contas-Alfa/actions/runs/47247553397) aprovou 91/91 instrumentados no primeiro commit de competência. O CI intermediário encontrou ligação de argumentos na rota errada e depois uma asserção de sensibilidade contando a regra de erosão. As duas correções entram em `e6a49ae`, aprovado em compilação, unitários e 93/93 instrumentados no [CI 47249526221](https://github.com/User-Hell/Contas-Alfa/actions/runs/47249526221). A validação visual e os portões restantes de §16.13 seguem abertos.

## Histórico da G1

## Checkpoint

- Branch `redesign/arcanum`, base de código `dca5353455d31673440ad25990053dd6640cd89b`.
- Base funcional consolidada: painel e recortes do Extrato, crédito e histórico anual de Cartões, limites recorrentes com acúmulo e prévia, periodicidade de fixos de mensal a anual e regras de domínio de Metas/Reserva. Consulte [REDESIGN.md](REDESIGN.md) para os detalhes e lacunas.
- Última validação recuperada da base: 73 unitários aprovados e testes instrumentados compilados. A execução instrumentada desse bloco permanece pendente.

## Trabalho local a consolidar

A cópia local contém Room 15, contas de Metas/Reserva, movimentos internos, distribuição em lote, histórico e integração com backup. A evidência da base antecede esse trabalho. Preservar o conteúdo local e verificar sua divergência em relação ao HEAD antes de qualquer edição.

## Próxima ação

Executar a validação disponível de Room 15, lote atômico, repetição sem duplicação, histórico, conservação patrimonial, recomposição, migração e restauração. Registrar evidências separadas para testes compilados e executados. Consolidar os resultados e alterações válidas. Preservar pendências de execução no Android, migração/restauração instrumentadas, alertas por limiar, composição visual e demais itens na matriz. Avançar nos contratos de Metas/Reserva e Compras conforme as dependências.

## Fontes

[Autorização G1](G1-AUTHORIZATION.md), [pacote Arcanum-Entrega-Work-93](https://chatgpt.com/library?file_id=libfile_bb1b5425dd288191b25acb2ff982e07a&account_id=personal), [G0 diagnóstico](https://chatgpt.com/library?file_id=libfile_14d2f126257881919f1e0a5af46ce45c&account_id=personal), [G0 matriz](https://chatgpt.com/library?file_id=libfile_85d209a422bc819196498a581ec35374&account_id=personal), [G0 visual](https://chatgpt.com/library?file_id=libfile_24771d650e708191bd9b8045caaee99d&account_id=personal) e [G0 decisões e plano](https://chatgpt.com/library?file_id=libfile_8766ce3bbcd48191b4f9bceb363a16e9&account_id=personal).

## Validação da retomada

- O commit `2842229` registra G1 e o checkpoint na branch dedicada. A comparação por hash identificou 18 arquivos locais do bloco Room 15 que ainda divergem da branch.
- SQLite em memória executou o SQL de migração 14→15. As novas tabelas conferiram com as colunas, chaves estrangeiras e índices exportados pelo Room. As entidades anteriores são idênticas nos esquemas exportados 14 e 15. Essa checagem não substitui a migração instrumentada no Android.
- O build Gradle offline parou na resolução do Android Gradle Plugin 8.13.2, antes da compilação ou execução dos testes. A tentativa com resolução online é o próximo ponto de verificação. Testes de lote, recomposição e restauração do trabalho local ainda precisam de execução no Android. O SDK local não contém um emulador instalado.

## Checkpoint WIP do Room 15

Os 18 arquivos locais de Metas e Reserva foram preservados neste commit WIP. A revisão incluiu comparação com o HEAD e triagem de credenciais e artefatos. Na criação deste checkpoint, o Room 15 ainda não foi compilado nem validado integralmente. A próxima ação é compilar e executar os unitários e instrumentados com as dependências existentes, sem publicar APKs ou releases.

## Validação no GitHub Actions

O WIP `634f598` preservou os 18 arquivos. [Execução 46202274518](https://github.com/User-Hell/Contas-Alfa/actions/runs/46202274518) no commit `1121112`: unitários aprovados e APKs de teste compilados sem alterar dependências. Instrumentação executou 51 testes, com 49 aprovados e duas falhas nas verificações de navegação do Extrato. Os cenários existentes de lote, conservação patrimonial e backup de Metas/Reserva passaram nessa execução. Ajustados os testes de navegação para identificar o campo de busca e o rótulo atual de filtro do dia. Nova execução necessária para confirmar. Validação D05/D06 integral segue pendente, incluindo critérios de aceite e os contratos ainda abertos em REDESIGN.md.

## Navegação e encerramento da composição

A execução 46202967892 interrompeu a instrumentação durante o descarte da Activity, em `Modifier.Node.runDetachLifecycle`. A pilha não identifica o modificador que entrou no estado inválido. No checkpoint `b00efd3`, a execução 46204087493 compilou, aprovou os unitários e terminou os 51 instrumentados com 50 aprovados. A falha restante foi a visibilidade de `ledger-search` no teste de navegação. O campo só entra na composição depois da primeira emissão de dados do Extrato. O teste agora espera essa emissão por meio da presença semântica do campo, mantém a asserção de visibilidade e aciona Voltar com a composição ociosa. O crash de descarte não se repetiu na segunda execução. A queda original pode ter mascarado a asserção e não está atribuída definitivamente a um defeito de interface. Confirmar o resultado de CI deste checkpoint.

## Fundação D07

Primeiro incremento do checkout combinado no domínio. A cotação deduplica produtos por ID, rateia frete e desconto em centavos, valida o residual e reaproveita a cotação de juros totais e o calendário de faturas. Cartões repetidos têm componentes separados e exposição agregada. Inclui três testes unitários de contrato. Consolidação de aquisição, persistência, metas, telas e matriz §16.13 seguem pendentes. O aceite integral de D05/D06 também segue aberto.

## Resultado da execução 46204787405

O commit `263458f` compilou e aprovou 74 unitários. A instrumentação terminou com 50 de 51 testes aprovados. A busca do Extrato e o retorno de Análises passaram. A falha foi na visibilidade de Fixos e salário, seção abaixo de Metas e Reserva na tela rolável de Planejar. O teste agora rola até a seção e mantém a asserção de visibilidade. O crash original de descarte não se repetiu e a causa permanece sem comprovação. Estabilização pendente de nova execução.

O incremento `c38381c` exibe a previsão de recomposição pelo aporte habitual e acrescenta cobertura de arredondamento, aporte zero e conclusão. D05/D06 ainda exigem os demais critérios em REDESIGN.md, incluindo planejamento temporário persistido, autonomia, ritmo, histórico mensal e aceite visual. O incremento D07 permanece sem integração com persistência e checkout na interface.

## Checkpoint D07 — confirmação no Room

[CI 46205554136](https://github.com/User-Hell/Contas-Alfa/actions/runs/46205554136) no commit `8c0eb39`: 78 unitários e 51 instrumentados aprovados. Estabilização encerrada. O crash original de descarte do Compose não foi reproduzido e sua causa permanece sem comprovação.

O checkout ganha identidade persistente e confirmação transacional em ShoppingRepository. Repetições idênticas retornam o mesmo registro, alterações para o mesmo ID são rejeitadas e produtos vinculados são protegidos nos fluxos legados. A confirmação registra saída à vista uma vez, usa compras do cartão para faturas e permite retirada explícita de metas comuns. Room 16 é aditivo. Ainda faltam entrada na interface, cobertura de restauração e remapeamento de vínculos na mesclagem de backups, edição/estorno composto e aceite visual e funcional §16.13. Pendências D05/D06 dos checkpoints anteriores continuam abertas.

[CI 46206681596](https://github.com/User-Hell/Contas-Alfa/actions/runs/46206681596) no commit `7c55591`: 78 unitários e 53 instrumentados aprovados. Os novos cenários exercitaram concorrência com o mesmo ID, repetição, rejeição de nova aquisição do mesmo produto, componentes no mesmo cartão e rollback após falha no segundo cartão. Ainda é preciso cobrir reabertura em banco de arquivo, retirada explícita de metas (inclusive insuficiência/rollback), restauração de backup e os demais cenários de §16.13. A próxima integração é ligar o comando à revisão de Compras e fechar os vínculos de estorno e restauração.

## Integridade de vínculos D07

O restauro valida relações entre aquisição, produtos, transação à vista e compras dos cartões. O importador aplica os mapas de ID de transações e produtos tanto nas colunas quanto nos documentos internos da aquisição. Colisões incompatíveis abortam a importação. Edição/exclusão direta de saída à vista e remoção ou troca de status de produto adquirido ficam protegidas enquanto o estorno composto está pendente. A seleção e confirmação na interface, estorno composto, cobertura de backup/mesclagem no CI, os demais critérios §16.13 e D05/D06 continuam pendentes.

## Revisão de Compras

A revisão para item individual e carrinho usa o comando transacional. A interface permite selecionar produtos, editar seus valores e ajustes, montar componentes independentes e escolher recursos de metas explicitamente. A cotação permanece no domínio. Aceite visual, instrumentação do fluxo, estorno composto, restauração por cenários e fechamento D05/D06 seguem abertos.

## Estorno composto

O estorno devolve todos os itens ao carrinho, remove uma única saída à vista, remove as compras dos cartões e recompõe os valores das metas na mesma transação. Faturas já pagas ou ajustadas exigem tratamento prévio para preservar a contabilidade. O registro histórico da aquisição permanece com a data do estorno, sem vínculos ativos. Na restauração, registros estornados preservam IDs como parte do histórico e registros ativos são remapeados. Compilação, teste de ida e volta e aceite §16.13 deste incremento aguardam CI. D05/D06 e refinamentos visuais ainda pendentes.

## Testes de integridade e histórico mensal

Foram acrescentados cenários instrumentados de estorno com devolução de meta, repetição do ID estornado, restauração com colisão de produto e despesa, repetição da mesclagem e preservação do histórico após excluir produto estornado. O histórico de Metas e Reserva agora distingue aportes brutos, retiradas e líquido na competência selecionada. Aguardando CI. a matriz §16.13 continua aberta, incluindo casos de falha de fatura, recriação da interface, reabertura de banco, migração e aceite visual. D05/D06 ainda precisam de ritmo, autonomia e planejamento temporário persistido.

[CI 46208123571](https://github.com/User-Hell/Contas-Alfa/actions/runs/46208123571) no commit `17d433d`, primeira tentativa: compilação e 79 unitários aprovados, 54 de 55 instrumentados aprovados. Os testes de estorno com meta e remapeamento do backup passaram. A falha foi `Failed to inject touch input` no teste de privacidade da Home, após o qual a suíte prosseguiu. Nova tentativa do mesmo job solicitada para verificar recorrência. Próximos pontos de aceite: preservar rascunho de componentes após recriação, instrumentar a confirmação pela interface, validar conflito de fatura e completar D05/D06. Sem publicação.

## Rascunho persistente do checkout

Room 17 adiciona a tabela local de rascunhos. Item individual e carrinho usam chaves separadas. A revisão grava seleção, preços como texto, ajustes, componentes e opções de metas, data e ID da operação. A confirmação aguarda a gravação do estado cotado e limpa seu rascunho na mesma transação. Rascunhos são locais à instalação. A integração de backup/restore do rascunho e as validações por recriação e reabertura do banco seguem pendentes. O histórico mensal de Metas e Reserva ainda usa mês civil. Na entrega de D03, o recorte deve vir do mesmo intervalo financeiro aplicado às demais telas e consultas, com testes nas duas fronteiras do intervalo.

O histórico consome o intervalo semiaberto de FinancialMonth. A configuração global do início de competência ainda precisa chegar como parâmetro desse contrato. Foram acrescentados testes de fronteira do período e de reabertura do Room, insuficiência da meta, limpeza transacional de rascunho e rejeição de gravação tardia após confirmar. Aguarda resultado de CI.

O histórico das metas ativas mostra ritmo em relação ao aporte planejado, com tolerância de 10%, a partir de pelo menos dois períodos completos entre os últimos três, sem usar o mês parcial da primeira movimentação. Restauração por substituição limpa rascunhos locais na transação antes de trocar os IDs das tabelas. Falta validar o fluxo completo de recuperação de rascunho na interface, concluir D05/D06 e depois seguir para Análises, Calendário e Simulador.

A segunda tentativa da [execução 46208123571](https://github.com/User-Hell/Contas-Alfa/actions/runs/46208123571) aprovou 79 unitários e 55 instrumentados. A falha anterior de injeção de toque na Home não se repetiu. O resultado se refere ao checkpoint `17d433d`. O Room 17 e o ritmo das metas são verificados nas execuções 46209330758 e 46209523336.

Na execução 46209330758, o teste novo de reabertura falhou na compilação porque RoomDatabase não é Closeable nesta versão. A fixture agora usa try/finally e fechamento explícito, sem alterar dependências. O teste depende de nova execução para confirmar o resultado.

[CI 46209829991](https://github.com/User-Hell/Contas-Alfa/actions/runs/46209829991) no commit `849f005`: compilação aprovada, 81 unitários e 56 instrumentados aprovados. O teste em banco de arquivo confirmou reabertura com o mesmo rascunho, preservação após rejeitar retirada superior ao saldo, limpeza ao confirmar e proteção contra gravação tardia. Também passaram as fronteiras do mês financeiro e a tolerância de ritmo. A falha de toque da Home não reapareceu. Ainda faltam recriação de Activity exercitando o editor, conclusão dos contratos D05/D06 (incluindo autonomia e plano temporário persistido), conexão da configuração global ao intervalo D03 e critérios restantes §16.13. Os módulos subsequentes seguem na ordem G1. Nenhuma publicação.

## Autonomia, competência financeira e backup de rascunhos

Room 18 conserva custo essencial e aporte temporário da Reserva. A projeção usa o aporte vigente e encerra a substituição do aporte habitual quando o saldo recompõe a referência. A autonomia usa saldo real e custo essencial informado manualmente. Permanecem abertos composição e fontes de despesas essenciais, integração do aporte ao orçamento e aceite D06.

Ajustes persiste o dia inicial do mês financeiro e o inclui no backup. Histórico e ritmo de Metas/Reserva, além da consulta realizada de Análises e de sua comparação anterior, usam o intervalo configurado. Contratos de vencimento e fechamento dos cartões permanecem por competência original. Ainda faltam reconciliação de Extrato, Calendário, simulador e outras consultas dependentes, gráficos com períodos que atravessam meses e testes integrados de configuração.

Backup passa a incluir rascunhos no schema 18, remapeando chaves de produto e preços/seleção no documento, preservando texto e identidade. Na mesclagem, o rascunho local prevalece para a mesma chave. Rascunhos de operações já confirmadas não são reabertos. Ainda faltam testes específicos de restauro e recriação de Activity. D05/D06/D07 e os critérios de aceite integrado seguem abertos. Sem publicação.

[CI 46211628656](https://github.com/User-Hell/Contas-Alfa/actions/runs/46211628656) no commit `71bbda4`: 81 unitários e 56 instrumentados aprovados. [CI 46211755020](https://github.com/User-Hell/Contas-Alfa/actions/runs/46211755020) no commit `8984f4c`: 81 unitários e 57 instrumentados aprovados, incluindo substituição e mesclagem do backup com o mesmo ID de operação, edição monetária intermediária e preferência do mês financeiro. Ainda faltam o teste de recriação da Activity com o editor aberto, integração do aporte temporário ao orçamento e os recortes do mês financeiro em Extrato e Calendário. O próximo bloco deve avançar o Calendário e a base isolada do Simulador geral.

## Competência transversal e Simulador geral

Extrato, Planejar, Análises e Calendário usam o intervalo configurado para lançamentos realizados. O Calendário mantém datas reais na grade e no link para o Extrato, distingue pagamentos e vencimentos e consulta compromissos dos meses civis sobrepostos. A Reserva acrescenta somente o aporte vigente ao orçamento da competência atual e desconta o progresso já movimentado da parcela ainda planejada. Pendem validação integrada de competência fora do dia 1, revisão das projeções e regras de recorrência, além de D05/D06/D07 já listados.

O Simulador geral já abre em Análises e salva cenários e referências congeladas em DataStore exclusivo. Primeira entrega: criação, reabertura, atualização explícita da referência, hipóteses mensais de margem e comparação original/simulado. Meses sem referência continuam sem estimativa. Pendem hipóteses estruturadas, duplicar/renomear/excluir pela interface, backup dos cenários, gráficos, aceite de isolamento e redesign visual completo. CI aguardando execução. Sem publicação.

[CI 46213084983](https://github.com/User-Hell/Contas-Alfa/actions/runs/46213084983) no commit `228cb1d`: 83 unitários e 57 de 58 instrumentados aprovados. Testes de orçamento, fronteira do período e armazenamento isolado passaram. Navegação falhou ao checar visibilidade de Análises após o retorno. O teste passou a aguardar o título visível, mantendo a asserção. [CI 46213664503](https://github.com/User-Hell/Contas-Alfa/actions/runs/46213664503) verifica o ajuste. A competência nos limites, histórico de projeção e alertas requer reconciliação adicional. D05/D06/D07 e os critérios integrados continuam abertos. Redesign completo ainda não iniciado neste bloco.

## Home Essencial e recorte de Análises

Primeiro incremento visual do módulo 01 §4 do pacote 93: Visão do mês com círculo segmentado e três resumos empilhados à direita. Kyu, arco e animações permanecem na composição compartilhada. Bento, Agenda, Analítico e aceite visual seguem abertos. Análises agora agrega o gráfico no intervalo financeiro configurado.

A execução 46213664503 aprovou 83 unitários e 57 de 58 instrumentados. A espera por visibilidade de Análises expirou após voltar do Extrato. O teste agora espera o título exato e rola o contêiner antes da asserção. Preservação da posição rolada é hipótese, a confirmar pelo CI. As pendências de Simulador, Calendário e D05–D07 continuam abertas. Sem publicação.

## Composições da Home

- Seleção Essencial, Bento, Agenda e Analítico persistida no DataStore. Cada opção tem composição própria após o cabeçalho compartilhado. Kyu, arco, animações e privacidade continuam no cabeçalho.
- A execução 46228251955 aprovou os testes unitários e compilou a instrumentação. Executou 58 testes instrumentados e registrou duas falhas: o teste de navegação encontrou Extrato sem seleção após voltar de um relatório, e a regressão da Home encontrou dois nós com o texto “Saldo previsto”. A regressão da Home agora procura o saldo na seção de previsão e mantém as verificações de geometria, valores e pagamentos. O teste de navegação aguarda a seleção e mantém a asserção. A causa da seleção fora do esperado ainda requer confirmação em execução.
- Ainda pendentes: confirmar compilação e instrumentação deste checkpoint, validar as composições em Android, validar a cascata, a exposição de crédito nos gráficos e a restauração do layout em backup, além de implementar as opções de visualização. Próxima ação: verificar o CI desta revisão e avançar as composições de Extrato, Fixos e Cartões conforme o pacote 93.

- Incremento da Home: cascata interativa com componentes do saldo previsto, exposição dos cartões com limite no gráfico de fatura e validação do identificador de layout na leitura do backup. Pendentes a execução de regressões, o aceite visual em Android, os estilos configuráveis e as composições dos demais módulos.

## Extrato

- A lista agrupada passou a integrar as linhas ao fundo, com ícone de categoria, metadados discretos e sinais de entrada e saída. A pesquisa foi posicionada junto ao cabeçalho. Foram mantidos os acessos a relatórios, filtros, exportação, ações de edição e os subtotais do recorte.
- GitHub Actions disparou as execuções 46229264142, 46229439666 e 46229531639 para os checkpoints da Home. A confirmação dos resultados e o aceite visual do Extrato permanecem pendentes. Próxima ação: acompanhar a validação instrumentada e avançar em Fixos e Cartões.

- Regressão Android escrita para trocar as quatro composições pela interface e verificar a persistência após recriar a atividade. Execução pendente no CI.

## Cartões

- Início da composição Carteira digital com carrossel, cor individual, elemento gráfico de chip, limite cadastrado e indicadores de seleção. Preservados os fluxos de fatura, parcelas, histórico e linha do tempo. Permanecem pendentes os demais critérios de composição da carteira e o aceite visual.

- A decomposição financeira da cascata passou ao domínio. O Essencial exibe o progresso da meta mensal quando há uma meta configurada. Os testes e o aceite visual dos últimos checkpoints continuam em acompanhamento.

### Validação dos checkpoints visuais

- `53352fa` / execução [46229264142](https://github.com/User-Hell/Contas-Alfa/actions/runs/46229264142): testes unitários e compilação instrumentada aprovados. Os 58 testes Android repetiram as duas falhas de 46228251955, pois essa revisão introduzia a persistência do layout e antecedia os ajustes de regressão.
- `ccd88cb` / execução [46229439666](https://github.com/User-Hell/Contas-Alfa/actions/runs/46229439666) e `bd4bd92` / execução [46229531639](https://github.com/User-Hell/Contas-Alfa/actions/runs/46229531639): testes unitários e compilação instrumentada aprovados, cada execução concluiu 58 testes instrumentados, com 57 aprovados. As duas aprovaram a regressão do saldo e ainda falharam no retorno de Análises.
- Último checkpoint de código `7c0eeeb`. Alterações desta sessão consolidadas na branch. Os resultados acima se referem aos commits indicados. A próxima ação é confirmar a seleção de Extrato após voltar de Análises e concluir os critérios visuais da Home e da Carteira digital, além da central de Fixos.

- As execuções 46229439666 e 46229531639 confirmaram que aguardar dez segundos não resolveu a navegação. O extrato detalhado aberto a partir de um relatório passou a tratar Voltar com um único pop da pilha. A regressão identifica o retorno pelo botão exclusivo de Análises e mantém a asserção de seleção da aba Extrato. A origem exata da falha anterior ainda não foi comprovada. Reexecução pendente neste checkpoint.


## Continuidade visual G1

- Home com Receita, Gasto, Calendário, Limites e Fixos na ordem aprovada. Bento apresenta círculos de limites em faixa horizontal rolável. Analítico mostra valor da fatura dentro do círculo quando há limite cadastrado, com percentual proveniente da exposição de crédito.
- Central de Fixos ligada ao atalho da Home, com mês, resumo separado de receitas, filtros de tipo/situação e ações existentes de cadastro, gestão e baixa. Pendentes histórico próprio, assinaturas, expansão e revisão completa dos formulários e estados.
- Carteira digital com painel de fatura por competência, datas lado a lado e filtros de parcelamentos. Pendentes atalhos e resumo de parcelamentos completos, ordenação, histórico e gerenciamento conforme os critérios do pacote 93.
- [46230113746](https://github.com/User-Hell/Contas-Alfa/actions/runs/46230113746), `603e917`: unitários e compilação instrumentada aprovados. 59 testes Android executados, 58 aprovados. Passou `homePresetsRemainDistinctAndSelectionSurvivesActivityRecreation`. A única falha foi `opensReportsUnderExtractAndKeepsShoppingAndPlanningInTheBar`, por timeout aguardando o retorno de Análises. A revisão seguinte vincula Voltar ao destino do extrato detalhado e identifica esse destino no teste, mantendo a asserção da aba Extrato. Reexecução pendente.
- Aceite visual em Android e revisão transversal conforme pacote 93 ainda pendentes. Personalização restante: variantes de Agenda, estilos de limites, layout modular (ordem, visibilidade, tamanho e expansão), paletas claro/escuro e editor de cores semânticas. Mantidas todas as pendências financeiras, funcionais e de validação anteriores.

## Diagnóstico do CI 46231019194

- `5a76ff4`: 57/59 instrumentados. O teste do Extrato detalhado falhou antes de acionar Voltar, na visibilidade do contêiner externo. Compras falhou procurando “Nova condição” depois do toque em “Simular compra”. O nó da folha estava ausente e a rolagem sequer começou.
- O NavHost recebia apenas o inset superior. O inset inferior ficava no conteúdo rolável, permitindo que a barra sobrepusesse itens que a lista já considerava no viewport. Agora o NavHost reserva esse espaço. O Extrato detalhado ganhou ação Voltar na interface. A regressão continua exercitando o Voltar do sistema e a seleção da aba Extrato. Confirmação causal e reexecução pendentes.

- Calendário com visualização mensal e agenda por data sobre a mesma fonte financeira. Simulador com cartões de cenários, duplicação isolada e seção de comparação mensal. Pendentes o aceite Android, a composição integral dos gráficos, a edição/gestão de cenários e hipóteses conforme o pacote 93, além dos demais módulos e personalizações já rastreados.

- Planejamento com resumo mensal e círculo de distribuição, barras separadas por fonte e acesso aos controles de edição existentes. O editor dedicado, ferramentas, objetivos ilustrados e painel completo de Limites permanecem abertos no aceite. A validação destes checkpoints depende do CI da branch.

- Alternância rápida claro/escuro na Home usa a preferência persistida já compartilhada com Ajustes. Variantes da Home, módulos configuráveis, paletas, cores semânticas, navegação e Kyu completos seguem pendentes. A regressão de Planejamento acompanha os novos rótulos e preserva a checagem monetária do alerta de déficit.

## Retomada G1 — compilação e Limites

- `ae53bd3` corrige o import de `Modifier.clip` para `androidx.compose.ui.draw.clip`. A execução 46232269312 falhou na compilação Kotlin de Planejamento, antes de executar a instrumentação. As regressões de navegação e Compras continuam sem resultado confirmado após a correção dos insets.
- Limites ganhou painel vertical de utilização e seleção por categoria, usando os gastos elegíveis do domínio. Faltam a segmentação por categoria no geral, a grade sincronizada de cartões, o editor aprovado e o aceite. Os critérios dos demais módulos e de personalização seguem abertos.

## Limites e validação após o inset inferior

- 46308347302 e 46308429073 aprovaram testes unitários e compilação Android. Em 46308347302 (`ae53bd3`) e 46308429073 (`1c84891`), passaram 58 de 59 instrumentados em cada execução. A cotação de Compras passou, inclusive o trecho que antes falhava em `performScrollTo`. A navegação ainda falhou antes de Voltar, esperando a tela detalhada e seu campo de busca (AppNavigationTest.kt:35).
- O teste tocava “Ver extrato do mês” após verificar apenas o título de Análises, em outro ponto do conteúdo rolável. Agora traz a ação para o viewport e confirma que está visível antes de tocar. As asserções do destino, Voltar e aba Extrato foram preservadas. Causa do timeout e reexecução ainda precisam de confirmação.
- Limites ganhou gráfico vertical segmentado e seleção compartilhada com a legenda e a grade. O editor usa um campo monetário direto e prévia com o gasto real da categoria. Permanecem pendentes paleta persistida por categoria, ordenação e menu da grade, avisos por limiar e aceite em Android.
- Metas e Reserva ganharam apresentação do progresso de cada objetivo no Planejamento. Compras e Análises continuam na fila do redesign. Os fluxos financeiros e critérios de aceite existentes continuam rastreados acima.

## Validação do checkpoint 8080331

- [46309230988](https://github.com/User-Hell/Contas-Alfa/actions/runs/46309230988) em `fdd6543` e [46309269595](https://github.com/User-Hell/Contas-Alfa/actions/runs/46309269595) em `8080331`: jobs concluídos com sucesso e 59 testes instrumentados aprovados em cada execução, incluindo navegação do relatório ao Extrato e simulação de compra. O resultado confirma a regressão exercitada nessas revisões. O aceite visual e os critérios de personalização permanecem abertos.

- Incrementos seguintes: Metas e Reserva têm seções próprias com operações existentes, e o recorte ativo segue o mês financeiro configurado. Compras reúne total, quantidade e acesso ao checkout no mesmo cartão. Análises destaca saldo real e disponibilidade separadamente da previsão. O CI dos novos commits, o aceite visual completo dos quatro módulos e os critérios de personalização do pacote 93 seguem pendentes.

## CI do checkpoint ed615f8

- [46310391782](https://github.com/User-Hell/Contas-Alfa/actions/runs/46310391782) (`02aaf2e`) e [46310446910](https://github.com/User-Hell/Contas-Alfa/actions/runs/46310446910) (`ed615f8`): compilação e testes unitários aprovados, 59/59 instrumentados em cada execução.
- [46310345902](https://github.com/User-Hell/Contas-Alfa/actions/runs/46310345902) (`c4a2da9`): 58/59 instrumentados. Falha intermitente em `opensReportsUnderExtractAndKeepsShoppingAndPlanningInTheBar`, na espera pela tela Análises (linha 32). A causa permanece em aberto mesmo após as duas execuções verdes.

- Bloco visual em validação: destinos próprios de Metas e Reserva a partir do Planejamento, filtros de Metas, reservatórios selecionáveis e abertura de Análises pelo resultado realizado. Operações e histórico reaproveitam o repositório existente, com recortes distintos. Aceite integral pendente: detalhes e mídia de Metas, proteção e custo essencial de Reserva, estrutura de Compras, gráficos e diagnóstico de Análises, além da personalização.

- Bloco visual consolidado em código: Metas e Reserva têm destinos e históricos separados, atalhos de aporte e retirada, reservatórios de Metas e painéis de recomposição e custo mensal na Reserva. Compras mostra composição segmentada por status no recorte e mantém o checkout do carrinho completo identificado. Análises mostra distribuição circular com seleção por categoria e mantém o acesso ao Extrato. Pendentes: detalhe e mídia de Metas, escudo e evolução da Reserva, coleções e ficha de Compras, evolução e diagnóstico de Análises, validação visual e personalização transversal.


## Retomada do checkpoint 87d01d7

[46313101471](https://github.com/User-Hell/Contas-Alfa/actions/runs/46313101471) aprovou os unitários, a compilação Android e 59/59 instrumentados. A causa da falha intermitente de navegação em 46310345902 continua aberta. Conferidos o HEAD, os cadernos do pacote 93 e D01–D12.

Fundação de evolução de Metas/Reserva: série de saldo real por competência, líquido do período, transporte do saldo anterior e retiradas. Cobertura adicionada para fronteiras, janela, meses vazios e futuro excluído. Validação deste incremento depende do CI. Permanecem os critérios de aceite listados acima.

Metas abre detalhes por ID com navegação de retorno, planejamento, movimentos, histórico individual e evolução. Reserva ganhou escudo de preenchimento ascendente e evolução. Os gráficos usam o livro de movimentos e a função de domínio do checkpoint 32fe5aa. O teste do saldo cobre histórico anterior à janela, mês sem movimentos, retirada e fronteira no dia 20. Aguardando CI; aceite visual, mídia, despesas essenciais, evolução dos demais módulos e personalização seguem pendentes.

Compras abre ficha do produto a partir do nome. Lista e ficha compartilham os comandos de status, cotação, confirmação e estorno. A ficha distingue preço desconhecido de zero, exibe a disponibilidade do domínio e preserva o contexto ao voltar. Galeria de coleções, mídia própria, meta vinculada, custo histórico detalhado e composições de revisão/checkout continuam abertos.

Análises ganhou evolução por competência em janelas de três e seis meses, com colunas de entradas/saídas, seleção do mês e resultado realizado. A consulta usa uma transação e as mesmas funções de razão e orçamento do painel mensal. Tudo, arraste, série de resultado, diagnósticos, benchmarks D09 e demais visualizações ainda pendentes.

Reservatórios de Metas têm contorno de seleção, semântica de seleção e linha no nível do preenchimento em gradiente. A instrumentação nova da ficha de produto verifica adicionar/retirar do carrinho com preço desconhecido, recriação da Activity e preservação do Extrato. Execução pendente neste commit. Ações de mídia e coleções continuam pendentes.

## Validação da retomada 7285ab1

Os cinco checkpoints 32fe5aa, 3a5f5be, ad3d634, a975047 e 7285ab1 concluíram o CI com sucesso (46320174163, 46320307102, 46320458946, 46320612198 e 46320681780). [CI consolidado](https://github.com/User-Hell/Contas-Alfa/actions/runs/46320681780): unitários e compilação aprovados, 60/60 instrumentados. Sem alterações Kotlin ou patches locais a recuperar. A falha intermitente anterior da navegação segue sem causa comprovada.

Agenda da Home oferece mensal e lista de compromissos em aberto, incluindo itens sem data. Ajustes e Home compartilham a preferência, com backup e restauração. Analítico ganhou uma agenda compacta de até três compromissos, distinta da grade mensal. Regressão de navegação cobre alternância e recriação. Aceite visual e as demais personalizações permanecem abertos.

Organização modular B.2: cada preset abre sua lista de componentes ativos e disponíveis pelo menu Layout. É possível adicionar, ocultar, subir, descer e restaurar a organização original com rascunho até Aplicar. Ordem e visibilidade têm chaves por preset no DataStore e no backup. Componentes compostos mantêm suas proporções internas; calendário só é consultado quando a agenda integra o preset visível. Formatos, densidade, arraste, prévia detalhada, estilos, temas, navegação, Kyu e critérios dos módulos ainda abertos.

Aparência ganhou rascunho em Ajustes com modos claro, escuro e sistema, seis paletas com miniaturas e destaque personalizado independente por modo. Aplicar salva em uma edição do DataStore; cancelar descarta. O tema do sistema acompanha mudanças do Android e o atalho da Home volta ao modo manual. Cores antigas servem de base até a personalização. Backup inclui modo e as duas cores. Editor individual de todos os papéis semânticos e validação visual ampliada continuam abertos.

Testes do checkpoint consolidado: backup real de DataStore/Room com substituição e mesclagem, preferências antigas, ordem independente por preset, preset vazio e conservação financeira; teste Compose de cancelamento, aplicação, recriação e restauração da organização Bento. Aguardar CI para registrar o resultado.

Kyu: editor por expressão com lista editável de frases, seleção fixa, aleatória ou sequencial, prévia, imagem/GIF local existente e fallback. Seleção de frase mantida na sessão do ViewModel; testes cobrem recomposição, troca de estado e não repetição imediata. Preferências por expressão seguem no backup. Permanecem múltiplas mídias por estado, enquadramento, movimento reduzido, comportamento avançado e demais critérios registrados. Resultado dos incrementos em validação.

Navegação §29.7: barra integrada/flutuante com 3–5 destinos, nomes opcionais, reordenação e restauração. Início pode mudar de posição, sua remoção é bloqueada. Retirado o botão central de adicionar conforme o pacote; Receita/Gasto permanecem na Home. O menu lateral ganhou atalhos para as quatro áreas primárias, Ajustes e disponibilidade protegida pela privacidade. Grupos expansíveis, memória de expansão, comparação de fontes ampliadas e aceite visual continuam abertos. Preferências de navegação entram no backup local.

CI 46330391594 (b71ef99): unitários e compilação aprovados, 59/60 instrumentados. O teste de privacidade tentou tocar em “Ocultar valores” sem encontrar o nó depois de aguardar o título do aplicativo. A fixture agora fixa a preferência inicial, espera a ação específica e restaura a preferência ao sair. Causa da intermitência anterior de navegação segue em aberto. Acrescentadas verificações de restauração de frases e navegação junto às paletas e à ordem modular. Aguardar CI consolidado.

Menu lateral: atalhos primários e grupos Organização financeira e Inteligência financeira abrem destinos funcionais existentes; expansão dos dois grupos persiste no DataStore/backup. Disponibilidade é obtida do mesmo resumo da competência selecionada da Home, com privacidade respeitada. Diagnóstico permanece pendente de implementação. Os gráficos e critérios visuais e financeiros anteriores seguem abertos.

## Retomada de d4a0087

HEAD conferido. [CI 46331478480](https://github.com/User-Hell/Contas-Alfa/actions/runs/46331478480): unitários e compilação aprovados; log Android confirma 62/62 instrumentados. O checkpoint 90355ae teve 61/62 em 46330808180 por falta do nó de reordenação da Home ao reabrir o editor. A execução verde atual inclui a regressão modular, privacidade, navegação, planejamento e ficha de produto. Causas das intermitências anteriores não encerradas. Não havia checkout Kotlin ou patches locais neste workspace. G1 e D01–D12 continuam vigentes.

Aparência edita oito papéis semânticos de forma independente por tema, com prévia, redefinição individual e restauração da aparência completa. Troca de paleta preserva escolhas explícitas; a redefinição individual retorna à paleta ativa. Textos principais usam ajuste de contraste em relação à superfície. Backup valida papéis conhecidos e ARGB opaco. Receitas, despesas, alerta e arco na Home e cor da evolução de Metas/Reserva já consomem os papéis. Ainda é preciso revisar a cobertura dos papéis em outras telas e testar contraste visual em todos os estados.

Home B.2/B: densidade muda o espaçamento entre módulos; Recentes e Vencimentos admitem meia largura quando a tela e a escala de fonte comportam. Ordem aceita arrastar pelo puxador e setas acessíveis. Editor mostra prévia esquemática do rascunho e oferece quatro estilos de limites. Opções e ordem são gravadas juntas por preset e integram backup. Teste de restauração passa a verificar os papéis semânticos de ambos os modos e as opções da Home. Validação em Android e revisão das demais variantes e indicadores seguem abertas.

CI anteriores conferidos na retomada: 46331236032 teve 61/62 e 46331331974 teve 60/62. Ambos encontraram “Disponível agora” duplicado no drawer fora da tela e na Home. O segundo também registrou timeout após recriar a ficha de produto. d4a0087 passou com 62/62. Monitorar recorrência sem atribuir causa definitiva à ficha.

Kyu aceita até cinco imagens/GIFs por expressão, preserva a mídia anterior na primeira posição e salva modo, seleção fixa e enquadramento por mídia. A seleção em sessão é independente das frases. A Home respeita movimento reduzido do Kyu e animações desativadas no Android, com primeiro quadro estático e arte original como fallback. Backup mantém nomes legados e valida inventário, tamanho e GIFs. Importação e remoção de arquivos são imediatas; a configuração de modo, enquadramento e frases usa Salvar expressão. Validação Android segue em andamento.

Navegação mostra prévia da barra durante a configuração e mantém a barra principal fora dos editores. Grupos do menu exibem estado de expansão para acessibilidade e destacam o destino ativo, inclusive o detalhe de uma meta. Diagnóstico ainda depende da integração de Análises. Validar tela estreita, fontes ampliadas e persistência de todos os acessos em Android.

Exportação e mesclagem limitam o conjunto de mídias do Kyu a 60 MB. A mesclagem acima desse limite falha antes de restaurar os dados; a importação valida o arquivo com o decodificador usado na restauração. Ajustes semânticos também chegam ao alerta do plano, aos reservatórios e às entradas no gráfico de evolução. O drawer respeita movimento reduzido. A cobertura visual em Android e os ajustes restantes do pacote seguem em aberto.

[46998349808](https://github.com/User-Hell/Contas-Alfa/actions/runs/46998349808) (db7bf64): unitários e compilação aprovados, 62/62 instrumentados. [46998660195](https://github.com/User-Hell/Contas-Alfa/actions/runs/46998660195) (e177b79): unitários e compilação aprovados, 61/62 instrumentados; recorrência na recriação da ficha de produto na linha 48. A seleção da ficha agora pertence ao estado salvo da navegação raiz e a ficha permanece aberta enquanto o Room emite os dados. A regressão verifica também status persistido e aba ativa. A hipótese de perda do estado do destino anterior ainda requer confirmação.

[46999113531](https://github.com/User-Hell/Contas-Alfa/actions/runs/46999113531) (e098bf5) e [46999271957](https://github.com/User-Hell/Contas-Alfa/actions/runs/46999271957) (9869092): unitários, compilação e 63/63 instrumentados aprovados em ambas. [46999495280](https://github.com/User-Hell/Contas-Alfa/actions/runs/46999495280) (29a9682): unitários e compilação aprovados, 62/63 instrumentados. Recorrência na espera pelo título de Análises após toque no Extrato (AppNavigationTest linha 32). O título da rota passa a ser exibido durante o carregamento; comparação e série só são observadas após o razão principal devolver a competência solicitada. A regressão distingue abertura do destino de carregamento e mantém as asserções do relatório e do Extrato. A origem do timeout anterior segue em investigação.

Metas §18 e §21: resumo interativo mostra o percentual ponderado, valor restante e aporte líquido na competência selecionada. Atalhos de aporte/retirada usam o objetivo selecionado ou abrem seletor. Cards separados, ordenação, atividade recente e previsão distinguindo aporte planejado de ritmo realizado. A previsão ignora período parcial inicial, considera retiradas e exige pelo menos duas competências completas. Ainda abertos mídia, prazo desejado, vínculos com Compras, editores e aceite visual. Testes do domínio acrescentados; validação do checkpoint em andamento.

[47000154564](https://github.com/User-Hell/Contas-Alfa/actions/runs/47000154564) (2d87d8e): unitários, compilação e 63/63 instrumentados, incluindo recriação da ficha de Compras. [47000730012](https://github.com/User-Hell/Contas-Alfa/actions/runs/47000730012) (ded8585) falhou na compilação pelo import de testTag. Corrigido em ef4e4fc. [47000817646](https://github.com/User-Hell/Contas-Alfa/actions/runs/47000817646) (ef4e4fc): build e unitários aprovados, 63/63 instrumentados, incluindo navegação, privacidade, Home modular, planejamento e ficha. A causa das falhas intermitentes anteriores continua aberta.

Reserva §24: cobertura mensal explícita no escudo, projeção de recomposição pontilhada a partir da referência persistida e atividade recente. Trajetória é calculada em domínio usando o aporte vigente, arredonda o prazo pelo teto e limita o último passo ao valor que faltava. A projeção não registra movimentos ou compromissos. Configuração individual de despesas essenciais e planejamento completo do objetivo/recomposição seguem em aberto. Teste de domínio inclui aporte zero, contribuição final parcial e horizonte longo. Aguardar CI.

Kyu admite escolher a arte original em modo fixo sem apagar imagens importadas. A Home e o menu compartilham o seletor de mídia da sessão. A cobertura alvo da Reserva usa meses equivalentes decimais, enquanto os ícones representam meses inteiros. Aguardando o CI do bloco consolidado.

[47002631957](https://github.com/User-Hell/Contas-Alfa/actions/runs/47002631957) (1eee5fc) parou na compilação: a opção de arte original usa arquivo nulo e o ramo animado ainda tratava o arquivo como obrigatório. O avatar agora resolve o fallback antes de entrar nos ramos estático ou animado. Validação do checkpoint consolidado pendente.

### Validação do bloco de personalização, Metas e Reserva

- [47002430062](https://github.com/User-Hell/Contas-Alfa/actions/runs/47002430062) (3f3914a): compilação e unitários aprovados; 63/63 instrumentados. Inclui o resumo de Metas e a trajetória de recomposição da Reserva.
- [47003347882](https://github.com/User-Hell/Contas-Alfa/actions/runs/47003347882) (9e694fd): compilação e unitários aprovados; 63/63 instrumentados. Consolida Home, Aparência, Kyu, navegação, Metas e Reserva, com as regressões de navegação, privacidade, rolagem da Home, planejamento e ficha de produto. As causas anteriores de intermitência de navegação e recriação da ficha permanecem abertas. O resultado é de execução automatizada; aceite de fidelidade visual em Android permanece pendente.

Critérios ainda abertos: variantes de indicadores e formatos da Home, prévia fiel e cobertura global de papéis semânticos, ajustes de acessibilidade visual e comportamento do Kyu; despesas essenciais por item, prazo/mídia/vínculos de Metas, edição dedicada de planejamento da Reserva; coleções, mídia, histórico e composições de revisão e checkout de Compras; evolução completa, diagnósticos e benchmarks de Análises, Calendário, hipóteses/gestão do Simulador, e itens transversais já registrados para Fixos, Cartões, Limites, Planejamento, Extrato e dados. Nenhuma publicação intermediária. D01–D12 mantidas.

## Compras — revisão e confirmação

HEAD eb68a47 conferido. Revisão e confirmação ocupam a tela de Compras em etapas distintas. Produtos e ajustes permanecem no rascunho ao voltar do pagamento. Seleção em lote não altera o carrinho. A confirmação continua vinculada à cotação canônica, ao rascunho salvo e ao comando D07; a data é editável. Teste Android cobre ida e volta e invariância do Extrato e do carrinho. Aceite integral §16.13, galeria de coleções, mídia, histórico e vínculos com Metas seguem abertos.

Kyu: o pacote 93 deixa os limites exatos de armazenamento como decisão técnica. O limite atual é cinco mídias por expressão, 12 MiB por arquivo e 60 MiB no conjunto. Importação e remoção alteram os arquivos imediatamente; voltar sem Salvar preserva essas operações e descarta rascunhos de modo, frases e enquadramento. Ainda falta validar cancelamento e restauração seletiva como um fluxo coerente de edição, incluindo restauração de mídias. Histórico de intermitências preservado.

[47006679998](https://github.com/User-Hell/Contas-Alfa/actions/runs/47006679998) (ccce6b1): compilação, testes unitários e instrumentação aprovados, incluindo a regressão de retorno da revisão de compra. O HEAD de entrada eb68a47 também passou em 47004541282. Seguimento: coleções com identidade própria e remapeamento explícito de vínculos de produtos na mesclagem de backups, além da matriz D07/§16.13 e demais requisitos já registrados.

### Compras — histórico de aquisições e data em edição

O histórico consulta os snapshots persistidos de aquisições, incluindo operações estornadas e compras sem lançamento. Mostra produtos, custos, ajustes e parcelas sem recalcular nem movimentar valores. O rascunho persiste a data digitada em campo próprio, inclusive vazia ou inválida, e mantém a data normalizada para compatibilidade. A confirmação exige data válida. A mesclagem preserva o novo campo e continua remapeando produtos nos mapas do rascunho. Coleções, mídia, vínculos explícitos com Metas e edição transacional de mídia do Kyu seguem em aberto. Aguardando CI.

[CI 47008556880](https://github.com/User-Hell/Contas-Alfa/actions/runs/47008556880) em 07e4371: compilação e testes unitários aprovados, OK (64 tests). Teste de restauração e mesclagem cobre a data incompleta. As intermitências anteriores permanecem registradas. O histórico ainda precisa dos filtros e gráficos do pacote 93 e de aceite visual.

### Compras — coleções

Room 19 adiciona coleções UUID e associações muitos-para-muitos com exclusão em cascata somente dos vínculos. Galeria filtra a lista, a ficha vincula e desvincula produtos e o gerenciamento cria, renomeia e exclui coleções. Carrinho e aquisição continuam organizados por produto. Backup mantém identidade da coleção, valida referências e remapeia IDs de produto durante mesclagem. Teste cobre colisão, repetição e exclusão da coleção sem excluir produtos. Cores/ícones editáveis, mídia, vínculo explícito com Metas, filtros do histórico e cancelamento de mídia do Kyu permanecem abertos. Aguardando CI.

Histórico de Compras usa lista virtualizada e decodificação, filtros e agregação em dispatcher de trabalho. Inclui busca por produto, estado, recortes de meses e barras do custo mensal das aquisições não estornadas. Registros incompatíveis são preservados e sinalizados sem interromper o histórico. Teste Android cobre snapshot válido e incompatibilidade. Restam gráficos e filtros contextuais adicionais do pacote. Aguardando CI consolidado.

CI 47011315806: compilação e unitários aprovados, 64/66 instrumentados. Duas fixtures antigas montavam seus próprios bancos com a sequência de migração encerrada na versão 18. Registrada a passagem 18→19 nessas fixtures sem alterar asserções. Aguardar nova execução.

[CI 47012534298](https://github.com/User-Hell/Contas-Alfa/actions/runs/47012534298) (8ed3b0b): compilação, unitários e OK (66 tests). Aprovados o remapeamento idempotente das coleções, a leitura resiliente do histórico e os dois upgrades legados. Os critérios restantes de D07/§16.13 e as intermitências anteriores continuam registrados.

CI 47013547205 em 277dc67: 65/66 instrumentados. O retorno do Extrato detalhado passou e o teste expirou na abertura de Histórico e fatura, linha 56. O Histórico agora exibe a rota enquanto carrega. O teste mantém 10 s para cada condição e verifica separadamente a chegada ao destino e a renderização da ação de lançamentos. A causa da recorrência anterior segue em aberto.

Room 20 adiciona ícone e cor às coleções e vínculo opcional de um produto a uma Meta. O vínculo é organizacional e não seleciona nem movimenta recursos no checkout. Backup valida a referência e remapeia o produto durante mesclagem. O teste de colisão e mesclagem repetida cobre vínculo e estilo. Mídia de produtos e cancelamento de mídia do Kyu continuam pendentes. Aguardando CI.

[CI 47017117960](https://github.com/User-Hell/Contas-Alfa/actions/runs/47017117960) em ad89e42: compilação, unitários e OK (66 tests). Passaram navegação do Histórico, upgrades legados e restauração/mesclagem dos vínculos de Compras. A recorrência anterior permanece documentada e sua causa não está conclusivamente isolada.

### Fotos de produtos

Room 21 armazena uma miniatura JPEG por produto. A ficha importa, troca ou remove a foto; nenhuma URI externa é necessária após a importação. Limites técnicos: 120 fotos e 64 KiB de texto codificado por foto, dentro do orçamento do manifesto. Restauração valida a miniatura e mesclagem reutiliza o mapa de IDs dos produtos, preservando a foto local em conflito. O teste de colisão cobre a foto e as fixtures recebem a migração 20→21. Galeria com fotos, mídia de Metas e cancelamento do editor do Kyu continuam abertos. Aguardando CI.

[CI 47032409596](https://github.com/User-Hell/Contas-Alfa/actions/runs/47032409596) em c2e72d3: compilação, unitários e OK (66 tests), incluindo upgrades e foto após mesclagem com colisão de ID. As pendências de mídia e o registro de intermitências continuam abertos.

### Mídia — lista e edição do Kyu

Miniaturas das fotos existentes aparecem nas linhas da galeria de Compras. O editor do Kyu mantém importações e substituições em cache isolado e marca remoções no rascunho. Voltar descarta o rascunho; Salvar instala os arquivos e restaura os anteriores se a gravação falhar. O rascunho acompanha a recriação da Activity, sujeito à retenção do cache Android. Ainda falta recuperação de interrupção abrupta durante a aplicação. Teste Android cobre descarte, falha e aplicação de substituição e remoção. Mídia de Metas e cobertura de seletores pela interface permanecem abertas. Os limites numéricos de produto continuam decisões do armazenamento atual e não são critérios prescritos pelo pacote. Aguardando CI.

Metas: detalhes permitem adicionar, trocar e remover foto. Room 22 conserva a mídia na mesma transação de backup que a meta, com identidade estável e exclusão em cascata. As mesmas verificações de JPEG são usadas em Compras e Metas. O teste de backup agora também verifica a foto vinculada à Meta. Limites preservados em Compras e reutilizados em Metas por tipo de mídia; os limites não são prescrições do pacote 93. Aguardando CI consolidado e aceite visual.

### D07 — regressão do checkout combinado

Cobertura Android adicional para falha no segundo cartão após início da gravação, com preservação da fatura quitada, do rascunho e dos dados anteriores. Verifica também pagamento à vista e dois cartões com fechamentos distintos na virada do ano, proteção do estorno de uma fatura quitada e compra sem lançamento financeiro. Nenhuma regra financeira foi alterada. Validação no CI pendente; estes casos não encerram §16.13 nem o aceite visual.

O CI 47040171320 compilou e aprovou unitários, com 67/68 instrumentados. O teste de mídia encontrou duas ações com rótulo igual na ficha e no diálogo. A confirmação agora tem rótulo próprio. Revalidação inclui também as regressões adicionais de checkout do commit 2caf35d.

[CI 47041329322](https://github.com/User-Hell/Contas-Alfa/actions/runs/47041329322) em c9522c8: compilação, unitários e OK (71 tests). Inclui galeria/remoção pela interface, migrações, mídia no backup, rollback do Kyu e regressões adicionais de checkout. Continuam abertos encerramento abrupto durante aplicação de mídia do Kyu, aceite visual e os critérios restantes de D07/§16.13.

Kyu: diário persistente escrito antes de tocar nas mídias ativas; DataStore grava o identificador do commit na mesma edição das frases e opções. No início do app, um diário não confirmado restaura os arquivos anteriores; um diário confirmado mantém os novos. Falha de restauração preserva diário e cópias. Testes simulam interrupção antes/depois do commit e original temporariamente indisponível. Aguardando CI.

Metas têm prazo desejado opcional por mês (Room 23), exibido separado das estimativas e validado no backup. O prazo não agenda aportes nem altera a projeção. Permanecem abertos editor dedicado, comparação de prazo e despesas essenciais individualizadas da Reserva. Aguardando CI consolidado.

CI 47044572372 e 47044668166: 71/72 instrumentados. A fixture antiga simulava sucesso sem gravar o novo marcador e, corretamente, a recuperação restaurava os arquivos antigos. O cenário de sucesso agora grava o marcador, e a aplicação verifica sua confirmação. Aguardando CI.

[CI 47045886879](https://github.com/User-Hell/Contas-Alfa/actions/runs/47045886879), segunda tentativa em 1e6c1f2: compilação, unitários e OK (72 tests). A primeira tentativa parou na intermitência conhecida de descarte Compose (runDetachLifecycle) em AppNavigationTest; nenhuma asserção foi alterada. D07/§16.13, despesas essenciais individualizadas, editores dedicados, D09, Calendário e D10 continuam abertos.

### Revisão de recuperação, backup e edição do Kyu

Falha ao recuperar o Kyu na inicialização preserva o diário e mantém o app acessível com arte original. Aplicação, importação, remoção, recuperação, escrita do backup e restauração compartilham uma trava; exportação/restauração esperam o diário ser resolvido antes de tocar nos arquivos. O editor captura frases, opções e remoções antes de suspender, e bloqueia controles durante a aplicação. Cobertura inclui DataStore reaberto e restauração efetiva do prazo por mesclagem e substituição, incluindo backup schema 22. Aguardando CI.

Reserva: editor dedicado cadastra, altera e remove despesas essenciais mensais manuais. Room 24 mantém itens e total na mesma transação; o custo agregado legado aparece como um item inicial. Backup valida coerência e teste restaura itens e total após limpeza. Prazo de Metas usa validação compartilhada AAAA-MM entre editor, persistência e backup. Ainda faltam seleção de fontes automáticas e demais editores aprovados. Aguardando CI consolidado.

[CI 47121057215](https://github.com/User-Hell/Contas-Alfa/actions/runs/47121057215) em 3ef1e2e: compilação, unitários e OK (75 tests). CI 47120756962 também verde no checkpoint de correções A01–A05. Limpeza de rascunhos abandonados, fontes automáticas de despesas essenciais e demais critérios da G1 seguem abertos.

Reserva: contas fixas recorrentes de despesa da competência podem ser vinculadas com identidade persistente; a validação rejeita fonte duplicada. O valor vinculado é a previsão da conta e pode ser atualizado explicitamente; fora do recorte, a tela identifica o último valor salvo. O fluxo não altera objetivo, recomposição nem obrigações. Metas compara separadamente prazo desejado com plano e ritmo. O Simulador ganhou nome editável e exclusão confirmada no armazenamento próprio de cenários. Outras fontes automáticas, atualização contínua, editores restantes, D09, Calendário e riscos residuais do Kyu seguem abertos. Aguardando CI consolidado.

D09: painel de diagnóstico determinístico com déficit realizado, categoria de maior saída (desempate estável) e aumento nas saídas pagas. Usa o razão já carregado e oferece acesso ao recorte de categoria. Testes cobrem empate, ausência e sinal. Diagnósticos adicionais, análise de desempenho em escala e visualizações de Calendário seguem abertos.

[CI 47132050238](https://github.com/User-Hell/Contas-Alfa/actions/runs/47132050238) em b5b6552: segunda tentativa aprovou compilação, unitários e OK (75 tests). Primeira tentativa 74/75, timeout na abertura de Análises pelo Extrato (AppNavigationTest.kt:32); nenhuma asserção ou espera foi alterada. A causa permanece aberta.

---

## Estado operacional arquivado antes da retomada de 2e3813f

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

---

## Estado operacional arquivado antes de Fixos em 44c9edc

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

---

## Estado arquivado antes da Reserva · 9ff6c7d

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

---

## Estado da Reserva arquivado em 1a9e70b

# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum) |
| Checkpoint funcional | `4151652`. Base da retomada `9ff6c7d`. |
| Workspace | Pasta de trabalho inspecionada sem checkout Git nem patches locais de código. |
| Fase | G1, bloco de Reserva. Aceite integral dos 14 módulos em aberto. [Publicação vigente](PROGRESSO.md) |

## Reserva e persistência

- As fontes parceladas usam IDs estáveis de Fixos, crédito legado e Cartões. Pagamentos gerenciados e crédito parcelado não entram nas médias das categorias. As médias continuam limitadas a competências encerradas.
- A estimativa usa a primeira competência com parcelas em aberto. Em faturas parcialmente pagas, o valor sugerido da parcela é nominal, pois o pagamento é lançado na fatura. Uma revisão do valor ou do prazo exige confirmação. O vencimento final confirmado limita a projeção. O objetivo, os movimentos e o valor histórico são preservados.
- A confirmação registra custo e saldo na data para recuperar a cobertura histórica. Room 28 adiciona a tabela de confirmações. ZIP formato 2 e cenários v7. O ZIP preserva prazos das fontes e mescla confirmações pelo ID. [Proveniência Room](ROOM-SCHEMAS.md)

## Validação

- [CI consolidado 47437482264](https://github.com/User-Hell/Contas-Alfa/actions/runs/47437482264) em `4151652`: compilação debug e androidTest, suíte unitária aprovada e **113/113 instrumentados**.
- [Exportação Room no CI 47435730705](https://github.com/User-Hell/Contas-Alfa/actions/runs/47435730705/job/145400268067). A comparação SQLite confirma que a migração 27→28 preserva os dados da Reserva e que a nova tabela corresponde ao JSON gerado. Esse CI compilou e aprovou os unitários. Na instrumentação, o fixture de atualização a partir da versão 9 falhou por ainda registrar migrações apenas até 27. O commit funcional inclui a correção.

## Pendências e ordem de retomada

1. Fixos: falta a regra de troca de âncora ou periodicidade de séries já movimentadas, especialmente com cobranças futuras já pagas. A implementação conserva o calendário cadastrado e oferece ajuste de valor por ocorrência ou por vigência. A edição direta de calendário fica em aberto até definir a transição entre as regras e o destino dos movimentos futuros. Conferir formulários, filtros integrados e lembretes por ocorrência em dispositivo.
2. Completar metas individuais, participação da Reserva e corredor de hipóteses em D10. Depois, integração Planejar/Limites, diagnósticos D09, Calendário e D12, nessa ordem. Na Reserva, conferir edição e restauração das origens na interface e a confirmação de revisões em dispositivo. [Matriz vigente](G1-MATRIZ.md)
3. Continuam abertas a correção de Compras pela interface e após recriação, a invariância de D10 sobre Kyu, notificações e falhas/reinício, a navegação Compose e o backup SAF com revogação ou interrupção. [Histórico de evidências](WORK-HISTORY.md) e [Compras §16.13](G1-COMPRAS-D07.md)
4. Desempenho de Análises ainda requer base persistente, consultas frias e aquecidas, renderização e memória. O benchmark anterior usou Room em memória, sem renderização. No PDF faltam descrições extensas, paginação em cenários extremos, valores grandes e reconciliação com o recorte na interface. O Preview `44c9edc` apresentou divergências substanciais relatadas pelo mantenedor. Após os blocos funcionais, confrontar as composições completas com o pacote 93 em dispositivo. Componentes isolados e CI verde não comprovam fidelidade visual.

A [autorização G1](G1-AUTHORIZATION.md) reúne D01–D12 e a precedência do pacote 93. O estado anterior está no [WORK-HISTORY](WORK-HISTORY.md).

---

## Estado D10 arquivado em 2b3af57

# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum) |
| Checkpoint funcional | `de99da7`. Base da retomada `9ff6c7d`. |
| Workspace | Pasta de trabalho inspecionada sem checkout Git nem patches locais de código. |
| Fase | G1, bloco D10. Aceite integral dos 14 módulos em aberto. [Publicação vigente](PROGRESSO.md) |

## Entregas e persistência

- `de99da7` captura a meta ativa pelo ID e o saldo disponível da Reserva. Aportes adicionais e uso explícito entram somente no cenário e respeitam os valores congelados. Hipóteses sem efeito, com fonte alterada, em conflito ou acima do saldo são identificadas. O corredor compara até três cenários sobre a mesma referência.
- `4151652` concluiu o bloco da Reserva. O CI da Reserva, as opções de término e o detalhe da migração estão preservados no [WORK-HISTORY](WORK-HISTORY.md).

- As fontes parceladas usam IDs estáveis de Fixos, crédito legado e Cartões. Pagamentos gerenciados e crédito parcelado não entram nas médias das categorias. As médias continuam limitadas a competências encerradas.
- A estimativa usa a primeira competência com parcelas em aberto. Em faturas parcialmente pagas, o valor sugerido da parcela é nominal, pois o pagamento é lançado na fatura. Uma revisão do valor ou do prazo exige confirmação. O vencimento final confirmado limita a projeção. O objetivo, os movimentos e o valor histórico são preservados.
- A confirmação registra custo e saldo na data para recuperar a cobertura histórica. Room 28 adiciona a tabela de confirmações. ZIP formato 2 e cenários v8, com leitura das versões anteriores. O ZIP preserva prazos das fontes e mescla confirmações pelo ID. [Proveniência Room](ROOM-SCHEMAS.md)

## Validação

- [CI consolidado 47439788021](https://github.com/User-Hell/Contas-Alfa/actions/runs/47439788021) em `de99da7`: compilação debug e androidTest, suíte unitária aprovada e **113/113 instrumentados**. 
- [CI consolidado 47437482264](https://github.com/User-Hell/Contas-Alfa/actions/runs/47437482264) em `4151652`: compilação debug e androidTest, suíte unitária aprovada e **113/113 instrumentados**.
- [Exportação Room no CI 47435730705](https://github.com/User-Hell/Contas-Alfa/actions/runs/47435730705/job/145400268067). A comparação SQLite confirma que a migração 27→28 preserva os dados da Reserva e que a nova tabela corresponde ao JSON gerado. Esse CI compilou e aprovou os unitários. Na instrumentação, o fixture de atualização a partir da versão 9 falhou por ainda registrar migrações apenas até 27. O commit funcional inclui a correção.

## Pendências e ordem de retomada

1. Fixos: falta a regra de troca de âncora ou periodicidade de séries já movimentadas, especialmente com cobranças futuras já pagas. A implementação conserva o calendário cadastrado e oferece ajuste de valor por ocorrência ou por vigência. A edição direta de calendário fica em aberto até definir a transição entre as regras e o destino dos movimentos futuros. Conferir formulários, filtros integrados e lembretes por ocorrência em dispositivo.
2. Concluir distribuição e integração Planejar/Limites. Em seguida, diagnósticos D09, Calendário e D12 nessa ordem. Em D10, conferir corredor, seleção e rótulos de hipóteses em dispositivo. Na Reserva, conferir edição e restauração das origens na interface e a confirmação de revisões em dispositivo. [Matriz vigente](G1-MATRIZ.md)
3. Continuam abertas a correção de Compras pela interface e após recriação, a invariância de D10 sobre Kyu, notificações e falhas/reinício, a navegação Compose e o backup SAF com revogação ou interrupção. [Histórico de evidências](WORK-HISTORY.md) e [Compras §16.13](G1-COMPRAS-D07.md)
4. Desempenho de Análises ainda requer base persistente, consultas frias e aquecidas, renderização e memória. O benchmark anterior usou Room em memória, sem renderização. No PDF faltam descrições extensas, paginação em cenários extremos, valores grandes e reconciliação com o recorte na interface. O Preview `44c9edc` apresentou divergências substanciais relatadas pelo mantenedor. Após os blocos funcionais, confrontar as composições completas com o pacote 93 em dispositivo. Componentes isolados e CI verde não comprovam fidelidade visual.

A [autorização G1](G1-AUTHORIZATION.md) reúne D01–D12 e a precedência do pacote 93. O estado anterior está no [WORK-HISTORY](WORK-HISTORY.md).

---

## Estado Planejar e Limites arquivado em ada8f0a

# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum) |
| Checkpoint funcional | `bfed85f`. Base da retomada `9ff6c7d`. |
| Workspace | Pasta de trabalho inspecionada sem checkout Git nem patches locais de código. |
| Fase | G1, bloco Planejar e Limites. Aceite integral dos 14 módulos em aberto. [Publicação vigente](PROGRESSO.md) |

## Entregas e persistência

- `1362659` liga a distribuição e o editor a Limites da mesma competência, com retorno ao rascunho. Guardar planejado tem controle proporcional e edição monetária. As categorias continuam definindo o total. `bfed85f` mantém Planejar selecionado nas duas rotas.
- `de99da7` captura a meta ativa pelo ID e o saldo disponível da Reserva. Aportes adicionais e uso explícito entram somente no cenário e respeitam os valores congelados. Hipóteses sem efeito, com fonte alterada, em conflito ou acima do saldo são identificadas. O corredor compara até três cenários sobre a mesma referência.
- `4151652` concluiu o bloco da Reserva. O CI da Reserva, as opções de término e o detalhe da migração estão preservados no [WORK-HISTORY](WORK-HISTORY.md).

- As fontes parceladas usam IDs estáveis de Fixos, crédito legado e Cartões. Pagamentos gerenciados e crédito parcelado não entram nas médias das categorias. As médias continuam limitadas a competências encerradas.
- A estimativa usa a primeira competência com parcelas em aberto. Em faturas parcialmente pagas, o valor sugerido da parcela é nominal, pois o pagamento é lançado na fatura. Uma revisão do valor ou do prazo exige confirmação. O vencimento final confirmado limita a projeção. O objetivo, os movimentos e o valor histórico são preservados.
- A confirmação registra custo e saldo na data para recuperar a cobertura histórica. Room 28 adiciona a tabela de confirmações. ZIP formato 2 e cenários v8, com leitura das versões anteriores. O ZIP preserva prazos das fontes e mescla confirmações pelo ID. [Proveniência Room](ROOM-SCHEMAS.md)

## Validação

- [CI consolidado 47442392687](https://github.com/User-Hell/Contas-Alfa/actions/runs/47442392687) em `bfed85f`: compilação debug e androidTest, suíte unitária aprovada e **114/114 instrumentados**. [CI 47441783611](https://github.com/User-Hell/Contas-Alfa/actions/runs/47441783611) também validou o retorno ao rascunho em `1362659`.
- [CI consolidado 47439788021](https://github.com/User-Hell/Contas-Alfa/actions/runs/47439788021) em `de99da7`: compilação debug e androidTest, suíte unitária aprovada e **113/113 instrumentados**. 
- [CI consolidado 47437482264](https://github.com/User-Hell/Contas-Alfa/actions/runs/47437482264) em `4151652`: compilação debug e androidTest, suíte unitária aprovada e **113/113 instrumentados**.
- [Exportação Room no CI 47435730705](https://github.com/User-Hell/Contas-Alfa/actions/runs/47435730705/job/145400268067). A comparação SQLite confirma que a migração 27→28 preserva os dados da Reserva e que a nova tabela corresponde ao JSON gerado. Esse CI compilou e aprovou os unitários. Na instrumentação, o fixture de atualização a partir da versão 9 falhou por ainda registrar migrações apenas até 27. O commit funcional inclui a correção.

## Pendências e ordem de retomada

1. Fixos: falta a regra de troca de âncora ou periodicidade de séries já movimentadas, especialmente com cobranças futuras já pagas. A implementação conserva o calendário cadastrado e oferece ajuste de valor por ocorrência ou por vigência. A edição direta de calendário fica em aberto até definir a transição entre as regras e o destino dos movimentos futuros. Conferir formulários, filtros integrados e lembretes por ocorrência em dispositivo.
2. Concluir diagnósticos D09, Calendário e D12, nessa ordem. Em Planejar, conferir edição das categorias com dados reais, recorte, margem deficitária e retorno após recriação. O total vem das categorias. Rateio automático exige regra de produto aprovada. Em D10, conferir corredor, seleção e rótulos de hipóteses em dispositivo. Na Reserva, conferir edição e restauração das origens na interface e a confirmação de revisões em dispositivo. [Matriz vigente](G1-MATRIZ.md)
3. Continuam abertas a correção de Compras pela interface e após recriação, a invariância de D10 sobre Kyu, notificações e falhas/reinício, a navegação Compose e o backup SAF com revogação ou interrupção. [Histórico de evidências](WORK-HISTORY.md) e [Compras §16.13](G1-COMPRAS-D07.md)
4. Desempenho de Análises ainda requer base persistente, consultas frias e aquecidas, renderização e memória. O benchmark anterior usou Room em memória, sem renderização. No PDF faltam descrições extensas, paginação em cenários extremos, valores grandes e reconciliação com o recorte na interface. O Preview `44c9edc` apresentou divergências substanciais relatadas pelo mantenedor. Após os blocos funcionais, confrontar as composições completas com o pacote 93 em dispositivo. Componentes isolados e CI verde não comprovam fidelidade visual.

A [autorização G1](G1-AUTHORIZATION.md) reúne D01–D12 e a precedência do pacote 93. O estado anterior está no [WORK-HISTORY](WORK-HISTORY.md).

---

## Estado D09 arquivado em 67db477

# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum) |
| Checkpoint funcional | `078aa4d`. Base da retomada `9ff6c7d`. |
| Workspace | Pasta de trabalho inspecionada sem checkout Git nem patches locais de código. |
| Fase | G1, bloco D09. Aceite integral dos 14 módulos em aberto. [Publicação vigente](PROGRESSO.md) |

## Entregas e persistência

- `11d61ff` mostra dependência da maior origem de renda, rigidez em relação às entradas previstas e cobertura da Reserva no recorte. As baixas da mesma série de renda são reunidas pelo ID. A falta de renda deixa a proporção indefinida. A proteção histórica usa custo e saldo confirmados no recorte, e compara referências disponíveis.
- `078aa4d` carrega Todo o histórico somente mediante seleção. Os recortes curtos conservam a consulta anterior. A competência sem movimentações tem indicação própria.
- `1362659` liga a distribuição e o editor a Limites da mesma competência, com retorno ao rascunho. Guardar planejado tem controle proporcional e edição monetária. As categorias continuam definindo o total. `bfed85f` mantém Planejar selecionado nas duas rotas.
- `de99da7` captura a meta ativa pelo ID e o saldo disponível da Reserva. Aportes adicionais e uso explícito entram somente no cenário e respeitam os valores congelados. Hipóteses sem efeito, com fonte alterada, em conflito ou acima do saldo são identificadas. O corredor compara até três cenários sobre a mesma referência.
- `4151652` concluiu o bloco da Reserva. O CI da Reserva, as opções de término e o detalhe da migração estão preservados no [WORK-HISTORY](WORK-HISTORY.md).

- As fontes parceladas usam IDs estáveis de Fixos, crédito legado e Cartões. Pagamentos gerenciados e crédito parcelado não entram nas médias das categorias. As médias continuam limitadas a competências encerradas.
- A estimativa usa a primeira competência com parcelas em aberto. Em faturas parcialmente pagas, o valor sugerido da parcela é nominal, pois o pagamento é lançado na fatura. Uma revisão do valor ou do prazo exige confirmação. O vencimento final confirmado limita a projeção. O objetivo, os movimentos e o valor histórico são preservados.
- A confirmação registra custo e saldo na data para recuperar a cobertura histórica. Room 28 adiciona a tabela de confirmações. ZIP formato 2 e cenários v8, com leitura das versões anteriores. O ZIP preserva prazos das fontes e mescla confirmações pelo ID. [Proveniência Room](ROOM-SCHEMAS.md)

## Validação

- [CI consolidado 47444244855](https://github.com/User-Hell/Contas-Alfa/actions/runs/47444244855) em `078aa4d`: compilação debug e androidTest, suíte unitária aprovada e **115/115 instrumentados**. O teste Android cobre proteção histórica e consulta de competência além de seis meses.
- [CI consolidado 47442392687](https://github.com/User-Hell/Contas-Alfa/actions/runs/47442392687) em `bfed85f`: compilação debug e androidTest, suíte unitária aprovada e **114/114 instrumentados**. [CI 47441783611](https://github.com/User-Hell/Contas-Alfa/actions/runs/47441783611) também validou o retorno ao rascunho em `1362659`.
- [CI consolidado 47439788021](https://github.com/User-Hell/Contas-Alfa/actions/runs/47439788021) em `de99da7`: compilação debug e androidTest, suíte unitária aprovada e **113/113 instrumentados**. 
- [CI consolidado 47437482264](https://github.com/User-Hell/Contas-Alfa/actions/runs/47437482264) em `4151652`: compilação debug e androidTest, suíte unitária aprovada e **113/113 instrumentados**.
- [Exportação Room no CI 47435730705](https://github.com/User-Hell/Contas-Alfa/actions/runs/47435730705/job/145400268067). A comparação SQLite confirma que a migração 27→28 preserva os dados da Reserva e que a nova tabela corresponde ao JSON gerado. Esse CI compilou e aprovou os unitários. Na instrumentação, o fixture de atualização a partir da versão 9 falhou por ainda registrar migrações apenas até 27. O commit funcional inclui a correção.

## Pendências e ordem de retomada

1. Fixos: falta a regra de troca de âncora ou periodicidade de séries já movimentadas, especialmente com cobranças futuras já pagas. A implementação conserva o calendário cadastrado e oferece ajuste de valor por ocorrência ou por vigência. A edição direta de calendário fica em aberto até definir a transição entre as regras e o destino dos movimentos futuros. Conferir formulários, filtros integrados e lembretes por ocorrência em dispositivo.
2. Concluir Calendário e D12, nessa ordem. Em D09, o histórico durável ainda cobre as regras temporais já registradas. A classificação de uma entrada avulsa como extraordinária exige evidência própria. Antecipação de renda exige datas e saldo inicial suficiente. Limiar de novos alertas e persistência da primeira evidência dos diagnósticos restantes seguem abertos. Em Planejar, conferir edição das categorias com dados reais, recorte, margem deficitária e retorno após recriação. O total vem das categorias. Rateio automático exige regra de produto aprovada. Em D10, conferir corredor, seleção e rótulos de hipóteses em dispositivo. Na Reserva, conferir edição e restauração das origens na interface e a confirmação de revisões em dispositivo. [Matriz vigente](G1-MATRIZ.md)
3. Continuam abertas a correção de Compras pela interface e após recriação, a invariância de D10 sobre Kyu, notificações e falhas/reinício, a navegação Compose e o backup SAF com revogação ou interrupção. [Histórico de evidências](WORK-HISTORY.md) e [Compras §16.13](G1-COMPRAS-D07.md)
4. Desempenho de Análises ainda requer base persistente, consultas frias e aquecidas, renderização e memória. O benchmark anterior usou Room em memória, sem renderização. No PDF faltam descrições extensas, paginação em cenários extremos, valores grandes e reconciliação com o recorte na interface. O Preview `44c9edc` apresentou divergências substanciais relatadas pelo mantenedor. Após os blocos funcionais, confrontar as composições completas com o pacote 93 em dispositivo. Componentes isolados e CI verde não comprovam fidelidade visual.

A [autorização G1](G1-AUTHORIZATION.md) reúne D01–D12 e a precedência do pacote 93. O estado anterior está no [WORK-HISTORY](WORK-HISTORY.md).

## Calendário antes da consolidação de 8afbec1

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

## Checkpoint 8afbec1 e retomada REV2

# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum), retomada de `9ff6c7d`. |
| Último checkpoint verde | `8afbec1` · [CI 47456476762](https://github.com/User-Hell/Contas-Alfa/actions/runs/47456476762), compilação, 133 unitários e 116/116 instrumentados. |
| Código do Calendário | `d35ff83` e `bfa127f`, validados em `8afbec1`. |
| Workspace | A pasta inicial não tinha checkout Git nem patches locais. O código está no remoto. |
| Persistência | Room 28, ZIP 2 e cenários v8. [Proveniência dos schemas](ROOM-SCHEMAS.md) |

## Entregas e evidência

- `d35ff83` registra saldo inicial assinado por competência e início, sem movimentar caixa. Na competência em curso combina a referência com o realizado sem reservas. Nas futuras usa a referência explícita. Adiciona filtros de cartão e estado na Agenda e de loja em Hábitos. Loja e categoria incidem sobre o mesmo produto.
- `8afbec1` manteve o acesso ao Extrato junto da competência no Histórico. As falhas intermediárias e a intermitência Compose foram preservadas no WORK-HISTORY.


## Próximas ações e pendências

1. Concluir gestão de dados, caches e redefinições de D12. Em seguida, reconstruir o sistema visual compartilhado e os módulos com o pacote 93 e a REV2.
2. Fixos: definir transição de âncora e periodicidade para séries com movimentos, inclusive pagamentos futuros. D09: falta uma fonte explícita para receitas extraordinárias, regra de antecipação e persistência da primeira evidência dos novos diagnósticos. Planejar conserva a edição por categoria até existir regra de rateio aprovada.
3. Exercitar Compras/§16.13 na interface e após recriação, invariância de D10 com Kyu, notificações e falha/reinício, navegação Compose e backup SAF com revogação ou interrupção. No PDF, conferir descrições extensas, paginação, valores grandes e recorte do Extrato.
4. Medir tela de Análises em base persistente, casos frio/quente e memória. O benchmark anterior usou Room em memória e excluiu renderização. O Preview serve como evidência de divergências. A precedência visual vigente é pacote 93, orientação REV2 e composições detalhadas do HTML. Preservar Kyu, geometria do arco, assets e animações protegidos. O aceite exige comparação da composição renderizada. O mantenedor identificou divergências em `44c9edc`. O aceite visual continua aberto.

[Decisões D01–D12](G1-AUTHORIZATION.md) · [Matriz G1](G1-MATRIZ.md) · [Compras §16.13](G1-COMPRAS-D07.md) · [Histórico de evidências](WORK-HISTORY.md)

## Primeiro checkpoint de D12 e sistema visual REV2

# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum), retomada de `8afbec1`. |
| Último checkpoint funcional aprovado | `b26af6a` · [CI 47569717643](https://github.com/User-Hell/Contas-Alfa/actions/runs/47569717643), compilação e unitários aprovados, 118/118 instrumentados. |
| Persistência | Room 28, ZIP 2 e cenários v8. [Proveniência dos schemas](ROOM-SCHEMAS.md) |
| Implementação visual | Tokens, navegação e fileira de filtros em `94084aa`. Extrato em `f262260`, com verificação renderizada pendente no [CI 47570365793](https://github.com/User-Hell/Contas-Alfa/actions/runs/47570365793). |

## Entrega e evidência

- D12 exibe espaço por grupo e limpa temporários antigos no cache. Redefinições de preferências, finanças e dados locais têm escopo explícito e oferecem backup. A operação usa o mecanismo recuperável da restauração. Os testes instrumentados cobrem preservação do catálogo, recomposição por ZIP e cache recente.
- A REV2 prioriza a composição detalhada no HTML sobre aproximações. Pacote 93 e decisões aprovadas regem os contratos. Preserve geometria e animações do arco, Kyu e assets protegidos.
- A fileira horizontal compartilhada foi aplicada às opções de tipo e categoria do Extrato, aos modos do Calendário e aos filtros de status e prioridade de Compras. A galeria de coleções mantém seus cards. O Extrato mantém um único acesso ao painel avançado, consulta e exportações do mesmo recorte.

## Pendências

1. Comparar as composições renderizadas com a referência e continuar pelos módulos inteiros. O aceite visual exige tema, tamanho e escala de fonte identificados. A captura do Preview `44c9edc` documenta divergências.
2. Fixos: transição de periodicidade com movimentos. Planejar: rateio entre categorias. Reserva: atribuição de pagamentos parciais da fatura a parcelas individuais. D09: origem extraordinária e critérios remanescentes de histórico e antecipação.
3. Manter abertas as validações de Compras §16.13, invariância de D10, notificações, navegação e backup SAF. Para PDF, conferir paginação, descrições extensas, valores grandes e reconciliação com o recorte. Para D09, medir base persistente, frio/quente, renderização e memória.

[Autorização e decisões](G1-AUTHORIZATION.md) · [Matriz G1](G1-MATRIZ.md) · [Compras §16.13](G1-COMPRAS-D07.md) · [WORK-HISTORY](WORK-HISTORY.md)

### Execução intermediária de Planejar

- [CI 47571770076](https://github.com/User-Hell/Contas-Alfa/actions/runs/47571770076), `9f6d458`, compilou e aprovou os unitários. A instrumentação terminou em 117/118. O teste de baixa parcial da Home expandiu o bloco de detalhes, mas não entrou na linha do fixo antes de aguardar “Previsto originalmente”. `914c7d7` acrescentou o clique explícito no fixo. As verificações de valores, estorno e geometria do arco foram mantidas.
- As capturas de Extrato e Planejar deste CI foram geradas em Android, 320×640, mdpi, fonte 1,0. SHA-256 do Extrato `e493cd83b7fbd88b671483172fd697b0b965212abc6abb86651866d4a174ff98` e de Planejar `6b358d47fabe18a3ee3967bc1e60e22b34fb48f47e7a477308cd7b1a93fa8f8d`. A captura de Planejar representa competência vazia, com resumo e início da distribuição. Os objetivos, as ferramentas e o editor exigem confronto separado.
- [CI 47572519689](https://github.com/User-Hell/Contas-Alfa/actions/runs/47572519689), `087bab5`: 118/119, com a mesma falha de entrada na baixa parcial de Fixos. [CI 47572713391](https://github.com/User-Hell/Contas-Alfa/actions/runs/47572713391), `914c7d7`: a baixa parcial passou, mas o teste de navegação procurou “Ver registros do plano” antes de a transição expor o controle na árvore mesclada. Resultado 119/120. `4226d51` aguarda o controle semântico do botão antes de rolar e tocar. A intermitência Compose histórica continua aberta.
- A captura Android do topo da Home em `914c7d7` mostrou o chevron do mês comprimido a 320 px. `4226d51` preserva os alvos dos dois chevrons e usa o Drawer para Ajustes quando o atalho de tema ocupa o terceiro controle do cabeçalho, conforme a composição da REV2. A captura da carteira separou a fatura de R$ 200,00 do comprometimento de R$ 600,00. Seu fundo claro vinha do fixture isolado. `4226d51` aplicou o fundo temático do aplicativo ao fixture e removeu o título duplicado no editor do Extrato.
- [CI 47573773407](https://github.com/User-Hell/Contas-Alfa/actions/runs/47573773407), `4226d51`, aprovou os unitários, a navegação e a baixa parcial. A instrumentação ficou em 119/120 porque o novo teste buscou R$ 200,00 na tela inteira. O valor aparece na fatura do cartão e no resumo da carteira. `3f2fe0d` passou a localizar os respectivos indicadores por identificadores semânticos antes de conferir os dois valores. Capturas renderizadas do topo da Home e da carteira com fundo temático, chevrons do mês visíveis e fatura distinta da exposição: Home `cf2f1a86a5044114496ae83c97a70d14e28854eb8a51060f797c452fc63f0e60`, Cartões `43b9625fd7ac566eb86764041adb349a1d45b177a5acd5a2dd7e437be43e1ce5`.
- [CI 47574599012](https://github.com/User-Hell/Contas-Alfa/actions/runs/47574599012), `3f2fe0d`. Primeira tentativa em 119/120: o teste de miniatura de Compras não encontrou o produto ao rolar a lista. Causa ainda não comprovada. A segunda tentativa do mesmo commit aprovou compilação, unitários e 120/120 instrumentados.

## Folha de gestão de Cartões

- `2a6b8cb` reutiliza os valores de `CardInvoice` e os comandos de quitação, estorno e correção. A carteira tem uma única ação para entrar na gestão da fatura. O editor usa a mesma face da carteira na prévia da cor e do limite.
- [CI 47609487399](https://github.com/User-Hell/Contas-Alfa/actions/runs/47609487399), tentativa 1, parou em `checkDebugAarMetadata` com HTTP 403 do Maven Central ao resolver `kotlin-bom:1.8.22`. A segunda tentativa compilou e aprovou os unitários e o teste de Cartões. Resultado 119/120, com `performMeasureAndLayout called during measure layout` no teste de baixa parcial da Home. A causa da exceção não foi comprovada.
- Na segunda tentativa, o conteúdo renderizado da folha apresentou competência, vencimento, valor, lançamentos e ações conforme o recorte de M03. Os cards ainda se confundem com o fundo da folha. SHA-256 da captura `213b97259a16c14c026b320ae534dfa402938887859595332bc1e5a983a97706`.
- A terceira tentativa do mesmo CI também compilou e aprovou os unitários e Cartões. Resultado 119/120. O teste de integração de Fixos tentou abrir os registros do plano antes que o botão estivesse disponível. `925bf5b` fez esse teste aguardar o botão e o teste de miniatura aguardar a lista carregada, preservando as verificações de baixa e mídia.
- [CI 47611534660](https://github.com/User-Hell/Contas-Alfa/actions/runs/47611534660), `925bf5b`, aprovou compilação, unitários e 120/120 instrumentados. A captura em tema escuro 320×640, mdpi, fonte 1,0, confirmou a separação tonal do resumo da fatura. SHA-256 `a7117f5e9e70af345fef9b4136b586f6bf91583abaae43c2651322edf8ffb443`. A captura cobre a área visível do conteúdo da folha com uma parcela. Estados, editor, demais subfluxos e comparação integral seguem abertos.
