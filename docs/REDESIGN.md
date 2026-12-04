# Redesign do Arcanum

> Registro cronológico dos primeiros incrementos do redesign. Para retomar, use o [estado operacional](WORK-STATE.md) e a [matriz vigente](G1-MATRIZ.md). A [autorização](G1-AUTHORIZATION.md) aponta as decisões D01–D12, o pacote 93 e os critérios críticos de Compras.

Desenvolvimento interno em `redesign/arcanum`, a partir de `wip/parte-3` no commit `cdeefa76e74fc751365f195fbab6c3a15a7fc8ea` (0.19.0, versionCode 31).

## Primeiro incremento

| Decisão | Fonte | Implementação | Verificação |
|---|---|---|---|
| D01 | Redesign §7, Integração §3 e autorização G1 | O Extrato calcula o card com a lista exibida e sinaliza os filtros ativos. A limpeza restaura o mês. A consulta usa o domínio financeiro e não escreve dados. | `TransactionTextTest` cobre saldo mensal, filtrado e vazio. `FinancialScreensTest` cobre busca, card, rótulo e restauração. |
| D03 · recorrência | Autorização G1 | Ocorrências de fixos usam `obligationDueDate` com o dia original cadastrado. O ajuste se aplica à ocorrência de cada mês. | Fixture de dia 31 com fevereiro comum, fevereiro bissexto, abril e maio. |

O painel único de filtros, os recortes personalizados de mês e as demais mudanças do núcleo têm escopo próprio. Antes de alterar consumidores financeiros, localizar a origem canônica e registrar o teste de reconciliação. A validação integrada inclui os critérios críticos de Compras, backup, isolamento do Simulador geral e atualização assinada sobre a versão anterior.

## Extrato · painel único

Redesign §7 e Integração §3. O botão de filtros fica logo abaixo do resultado. O painel permite escolher tipo, categoria e intervalo dentro do mês exibido. A aplicação é explícita; cancelar conserva a consulta anterior. O card, os subtotais por dia e o CSV usam as mesmas movimentações visíveis. A barra representa saídas e saldo remanescente sobre as entradas e sinaliza déficit ou ausência de entradas.

As origens vêm da montagem do extrato, dos identificadores dos pagamentos e do vínculo persistente de compra. O filtro não depende do nome da categoria exibida. A classificação representa a origem do pagamento existente, portanto um pagamento agregado de fatura permanece no tipo Cartão. Os novos vínculos de aquisição dependem do checkout combinado. A instrumentação de `FinancialScreensTest` cobre aplicação e cancelamento, além da busca e restauração do total mensal.

## Cartões · crédito comprometido

Redesign §11 e Integração §4. A utilização do limite soma o saldo em aberto de todas as faturas do cartão selecionado, incluindo parcelas futuras e faturas em atraso. Faturas e parcelas usam o mesmo cálculo de saldo, sem contar a mesma parcela duas vezes. O mês da tela seleciona a fatura apresentada; o crédito comprometido reflete o estado atual. Limite ausente deixa a disponibilidade indefinida e excesso aparece separado. A compra continua sem bloqueio por essa indicação.

- Teste unitário `CardExposureTest`: saldo em aberto distribuído por competências, parte não detalhada, cartão sem limite, quitação e excesso.
- Instrumentação pendente em Android: `ObligationPaymentsTest` para pagamento parcial, quitação e estorno com efeito no crédito e no caixa. A validação visual do anel, carrossel e composição completa de Cartões continua pendente.

## Critérios do Extrato ainda pendentes

Executar `FinancialScreensTest`, `AppNavigationTest` e `ArcanumFeaturesTest` em Android. Validar também composição do Extrato e do painel, teclado, fonte ampliada, estados vazio e negativo, datas-limite, combinações de filtros e edição/exclusão vinculada. A confirmação de exclusão compacta e o aceite visual integral seguem pendentes.

## Limites · utilização e prévia

Redesign §§16–17 e Integração §6. Home, Planejar e prévia do editor usam a mesma utilização da categoria. O cálculo mantém a diferença em centavos e o percentual acima de 100%; apenas o preenchimento visual para no máximo. A prévia na criação, na edição e nas sugestões usa os gastos existentes, sem alterar dados antes de salvar. Zero não habilita o salvamento. O teste unitário cobre ausência de gasto, limite atingido, gasto fracionário e excesso.

Pendências deste módulo: composição final V2, campo monetário sem caixa, vigência recorrente, política e persistência de carryover, alertas por limiar e aceite instrumentado e visual. A prévia atual usa o componente existente da lista de limites.

### Acúmulo de limites · contrato puro D04

A cadeia calcula limite-base, sobra anterior e limite efetivo por categoria e competência. Só há acúmulo entre meses consecutivos com a opção ativa. A folga positiva do limite efetivo pode seguir para o mês seguinte. Excesso, mês ausente e opção desativada interrompem a transferência. Uma correção histórica recalcula a cadeia a partir dos insumos, sem gravar receita, despesa ou alerta. Este incremento valida o contrato puro; vigência persistida, integração com consultas de gastos e configuração no editor ainda não estão disponíveis.

### Vigência recorrente e integração D04

O esquema 13 adiciona regras por categoria e mês efetivo, preservando limites mensais anteriores. Os limites mensais explícitos têm prioridade e interrompem o transporte naquele mês. Remover um limite recorrente encerra a regra da competência escolhida em diante. Home e Planejar exibem o limite efetivo, e o editor identifica base e saldo acumulado. O teto agregado do orçamento considera as bases. O cálculo usa apenas gastos elegíveis e recalcula a partir dos lançamentos persistidos. O backup versionado inclui as regras e aceita arquivos anteriores sem a tabela.

Pendentes: execução instrumentada do teste de vigência, migração e restauração em Android, prévia do próximo limite, histórico visual e alertas por limiar.

### Reconciliação dos limites com acúmulo

Planejar mostra limite efetivo, base planejada, gasto elegível das categorias com limite e soma do restante positivo por categoria. O excesso em uma categoria não consome a folga de outra. A margem planejada usa a base, e a disponibilidade continua limitada pelo caixa após reservas. A Home identifica a base no resumo do plano e usa o limite efetivo nos indicadores por categoria. O editor mostra uma estimativa do próximo limite supondo que a regra continue e os gastos atuais permaneçam como registrados.

Pendências: validar a prévia e a reconciliação em Android, executar os testes instrumentados, verificar migração e restauração de backup e implementar alertas por limiar. A estimativa do editor ainda não consulta regras futuras já programadas.

### Categorias independentes e confirmação do Extrato

O cenário instrumentado cobre uma categoria excedida e outra com saldo acumulado. Confere o alerta visual de ritmo, o restante por categoria, o teto pelo caixa e a ausência de transferência de saldo. Alertas por limiar continuam pendentes.

A exclusão no Extrato passa por diálogo compacto com descrição, valor e aviso específico para parcelas. Pagamentos gerenciados continuam fora desse comando. A execução instrumentada e o aceite visual do Extrato, a migração, a restauração de backup e a consulta de regras futuras na estimativa permanecem pendentes.

### Prévia do próximo limite com vigência programada

Home e Planejar consultam o mês seguinte ao abrir o editor recorrente. A prévia considera alterações de base, opção de acúmulo, limite mensal explícito e encerramento já programados. Um limite mensal explícito prevalece e não recebe sobra. O cálculo permanece estimativo porque depende dos gastos registrados no mês atual. O teste unitário cobre continuidade, mudança com e sem acúmulo, limite mensal explícito e encerramento. Aceite visual e execução em Android continuam pendentes, assim como alertas por limiar, migração e restauração.

### Fixos · periodicidade em meses

Redesign §28 e Integração §19. O cadastro aceita periodicidade mensal, bimestral, trimestral, semestral ou anual, para receitas e despesas. A competência inicial ancora a programação e o valor integral aparece apenas no mês da ocorrência. Pagamentos registrados são preservados na leitura histórica. O esquema 14 adiciona uma coluna opcional; fixos existentes e backups sem a coluna continuam mensais.

A suíte instrumentada inclui valor anual integral, mês intermediário, virada de ano e quitação no Extrato. Execução Android, migração, restauração e aceite visual seguem pendentes. Ainda faltam recorrências semanal e quinzenal, classificação de assinaturas, edição da periodicidade e composição final do cadastro. Alertas por limiar de categoria continuam pendentes.

### Cartões · histórico anual

O histórico consulta o mesmo snapshot de faturas e pagamentos da carteira, por cartão e ano. Mês sem registro fica distinto de fatura de valor zero. Uma fatura registrada abre seu detalhe existente. Teste unitário cobre filtro de cartão, virada anual e zero. Execução em Android, navegação e aceite visual do histórico seguem pendentes.

### Metas e Reserva · regras de domínio

- D05, Redesign §23 e Integração §14. A sugestão automática divide em centavos por igualdade, aporte mensal ou pesos 3/2/1. Respeita caixa livre e capacidade de cada meta, redistribui excedentes, exclui estados inelegíveis e resolve empates pelo ID. A sobra permanece livre. Os testes cobrem as três estratégias, capacidade, saldo insuficiente, estados inelegíveis e pesos zero. Persistência em lote, confirmação, edição manual e interface ainda pendentes.
- D06. Recomposição preserva a referência anterior à primeira retirada durante um déficit. A data final do aporte temporário restaura o habitual sem liquidar o déficit. Os testes cobrem retiradas sucessivas, recomposição efetiva e vigência. Persistência, cálculo de autonomia atual, integração ao planejamento e aceite visual ainda pendentes.

### Metas e Reserva · persistência e movimentos (D05/D06)

O esquema 15 conserva as tabelas legadas e adiciona contas e movimentos com chaves compostas por operação e conta. A confirmação revalida caixa e capacidade em transação única, preserva a identidade de tentativas repetidas e mantém aportes e retiradas fora do Extrato. A disponibilidade considera o movimento líquido ocorrido no mês; saldo real, receitas e despesas continuam sendo calculados sem os movimentos internos. A retirada da Reserva preserva a referência original enquanto faltar recompor o saldo. O backup inclui contas e movimentos, aceita versões anteriores e rejeita colisões com conteúdo divergente.

Planejar oferece cadastro de metas e Reserva, aporte, retirada, histórico e distribuição automática ou manual mediante confirmação. A interface preserva o controle de dinheiro guardado legado como operação independente; seus valores anteriores não são convertidos automaticamente em metas. Seguem pendentes composição visual completa, métricas de ritmo e aportes brutos, previsão de conclusão, configuração de aporte temporário e autonomia da Reserva, integração das metas planejadas ao orçamento e vínculo com Compras.

Aceite pendente em Android: lote atômico e repetição, caixa e Extrato sem lançamentos artificiais, retirada e recomposição, bloqueio de arquivo com saldo, atualização Room e restauração de aportes/retiradas. Alertas por limiar, aceite visual e demais testes instrumentados continuam pendentes.
