# Manutenção do Arcanum para iniciantes

Comece pelo [Progresso](PROGRESSO.md) para conferir a versão instalada e a branch de desenvolvimento. O repositório é privado. Quem for ajudar precisa ter acesso aos arquivos da branch analisada.

## 1. Reproduza com valores fictícios

Abra a tela, anote o mês selecionado e escreva os passos na ordem. Inclua versão do Arcanum, Android, resultado esperado e o que aconteceu. Em problemas de pagamentos, anote separadamente competência, vencimento e data em que pagou. Exporte um backup em **Ajustes → Dados → Exportar ZIP** antes de testar operações com dados reais.

Exemplo: recebi R$ 3.000, gastei R$ 600 e tenho um fixo aberto de R$ 800. Antes do pagamento, o saldo real é R$ 2.400 e o previsto é R$ 1.600. Depois de pagar integralmente na mesma competência, ambos devem mostrar R$ 1.600. Se o previsto cair novamente, registre o valor exibido e se a despesa apareceu duas vezes no Extrato.

## 2. Ache a parte do código

Localize a tela em [Interface](INTERFACE.md), a regra em [Requisitos](REQUISITOS.md) e o ponto de cálculo em [Arquitetura](ARQUITETURA.md). Procure o texto visível do botão na busca do Android Studio, depois siga a função chamada no clique.

| Sintoma | Onde começar |
| --- | --- |
| Saldo, arco ou disponibilidade errados | `finance/HomeStatus.kt`, `data/FinanceRepository.kt`, `HomeStatusTest.kt` |
| Fixo, fatura, pagamento parcial ou estorno duplicado | `data/ObligationAccounting.kt`, `data/ObligationSnapshot.kt`, `data/Cards.kt`, `ObligationPaymentsTest.kt` |
| Parcela, moeda ou juros errados | `finance/CreditSchedule.kt`, `finance/PurchaseSimulation.kt`, `PurchaseSimulationTest.kt` |
| Data no calendário | `finance/FinancialCalendar.kt`, `feature/CalendarScreen.kt`, `FinancialCalendarTest.kt` |
| Backup, lembrete ou mídia | `backup/BackupRepository.kt`, `backup/BackupFormat.kt`, `tools/FinanceTools.kt`, `BackupRegressionTest.kt` |
| Filtro ou busca no Extrato | `feature/TransactionsScreen.kt`, `finance/TransactionSearch.kt`, `TransactionTextTest.kt` |

## 3. Faça uma alteração pequena e teste

1. Em um checkout limpo, rode `git status --short`. Se houver arquivos alterados, confira de quem são antes de editar ou desfazer.
2. No Android Studio, abra **Get from VCS**, selecione o repositório e faça checkout de `redesign/arcanum` e confirme o HEAD no [WORK-STATE](WORK-STATE.md). Use uma branch derivada para reproduções isoladas. Use Java 17, Android SDK 36 e Gradle 8.13, conforme o workflow.
3. Em `app/src/test`, abra o teste correspondente e use o triângulo verde ao lado do método ou da classe. Pelo terminal, na raiz do projeto, rode `gradle :app:testDebugUnitTest --tests '*HomeStatusTest'`. Para rodar todos os unitários, use `gradle :app:testDebugUnitTest`.
4. Se o app duplica o cálculo em dois lugares, siga o domínio existente. Corrija a origem e repita o caso com pagamento, estorno e uma segunda tentativa. Para o resultado no emulador, confira a etapa de instrumentação do GitHub Actions. Testes em `app/src/androidTest` precisam de Android. Uma execução pulada ou um emulador que fecha antes de iniciar não conta como resultado aprovado.
5. Revise o diff, faça um commit pequeno e atualize o [estado operacional](WORK-STATE.md) conforme a rotina abaixo. Em correções de lógica, registre o cenário reproduzido e o teste que passou. Se a build local pedir a chave oficial, use a configuração do CI para validar. A chave e a senha ficam fora do código e do chat.

## 4. Desfaça com segurança

Para mudanças locais, use a vista **Git → Local Changes** do Android Studio para revisar o diff. Use **Rollback** apenas nos arquivos que você quer descartar. Uma mudança local descartada ali pode ser perdida. Se o commit já foi enviado e precisa ser desfeito, use `git revert SHA_DO_COMMIT` na sua branch. Isso cria um novo commit de reversão. Reverter código não desfaz transações feitas dentro do app.

## Pedido pronto para outra IA

> Leia PROGRESSO, INTERFACE, REQUISITOS e ARQUITETURA na branch informada. Comece em leitura. Para os passos abaixo, localize a tela, a função e o teste. Explique a regra esperada e mostre evidência no código. Diga a menor correção e como testar. Separe o que você executou do que inferiu e espere autorização antes de editar ou publicar.

## Mapa e tutoriais por tarefa

- [Mapa do projeto](MAPA.md) liga sintomas a telas, funções e testes.
- [Tutoriais](TUTORIAIS.md) detalha diagnóstico de CI, migrações, backup, lembretes e assinatura.


## Responsabilidade dos documentos

| Documento | Conteúdo mantido |
|---|---|
| [WORK-STATE](WORK-STATE.md) | Estado operacional único. HEAD funcional, CI, riscos e próximas ações. |
| [WORK-HISTORY](WORK-HISTORY.md) | Evidências cronológicas arquivadas. Atualize apenas ao mover um checkpoint que deixou de ser vigente ou ao corrigir uma evidência com fonte. |
| [G1-AUTHORIZATION](G1-AUTHORIZATION.md) e pacote 93 | Decisões e especificação aprovadas. Mudanças normativas dependem do mantenedor. |
| [G1-MATRIZ](G1-MATRIZ.md) e [G1-COMPRAS-D07](G1-COMPRAS-D07.md) | Implementação, prova, teste pendente e aceite por critério. D07 registra os cenários críticos de Compras. |
| [Arquitetura](ARQUITETURA.md), [Interface](INTERFACE.md) e [Mapa](MAPA.md) | Camadas e contratos técnicos, inventário de telas, e pontos de entrada para investigação. |
| [Schemas Room](ROOM-SCHEMAS.md) e `app/schemas/` | Exportações do compilador e proveniência por versão. O código é a fonte do esquema e das migrações. |
| [README](../README.md), [Primeiros 30 minutos](PRIMEIROS_30_MINUTOS.md), [Tutoriais](TUTORIAIS.md) e este guia | Entrada no projeto, preparação do ambiente, procedimentos de teste e manutenção. |
| [Progresso](PROGRESSO.md), [notas de release](releases/) e [Atualizar no celular](ATUALIZAR_NO_CELULAR.md) | Publicações oficiais, notas por versão e passos de instalação. Atualize com os metadados da release publicada. |
| [Chave de assinatura](CHAVE_DE_ASSINATURA.md) | Procedimento de custódia e fingerprint público. |
| [Requisitos das Partes 1–3](REQUISITOS.md), [Redesign](REDESIGN.md) e registros das Partes 2 e 3 | Referência histórica. As decisões da G1 permanecem na autorização e no pacote 93. |

## Rotina ao encerrar um bloco

1. Confira a branch, o HEAD, o diff e o workspace. Anote o SHA do código efetivamente validado, inclusive quando um commit documental vier depois.
2. Atualize o WORK-STATE por substituição do estado ativo. Mova a evidência que perdeu vigência para WORK-HISTORY quando ela ainda for necessária. Registre conclusão real do CI, classes que falharam e hipóteses sem causa comprovada.
3. Atualize apenas os critérios afetados nas matrizes. Diferencie código presente, teste executado, teste aprovado e aceite visual. Se o banco mudar, versione a exportação Room do mesmo commit e registre os caminhos de migração exercitados.
4. Confira links e caminhos. Para Markdown puro, use revisão e validação documental. Para schema, confira geração e compatibilidade com o build correspondente. Reserve a suíte Android para mudanças com impacto funcional ou validação explicitamente solicitada.
