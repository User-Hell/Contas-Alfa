# Parte 3 — ponto de retomada

Base: Arcanum v0.18.0. Esta branch contém o domínio e a persistência do fechamento, com integração às telas pendente.

- Fechamento: `MonthlyClosing.kt` adapta `MonthlyBudget` para comparar planejamento original, revisão e execução. O original é opcional para evitar fabricar histórico anterior à captura. A despesa planejada soma obrigações e orçamento do dia a dia. A reserva realizada é mostrada separadamente. O saldo final conserva a definição de saldo real. A captura persistente guarda o primeiro plano informado por competência, inclusive após ajustes retroativos. Meses sem captura continuam sem original. Falta ligar a captura e a apresentação ao Histórico e mostrar categorias e ocorrências.
- Transição: continuar usando a competência original para a obrigação e a data efetiva para o caixa. Sem transportar saldo, inventar receitas ou copiar metas. O domínio atual apresenta atrasados do mês anterior junto às obrigações atuais em aberto. Não somar esse valor novamente no mês de origem.
- Histórico de fixos: aproveitar ocorrências, ajustes e pagamentos existentes. Falta versionar o modelo recorrente por competência para que um reajuste não altere competências anteriores. Projetar apenas quando houver regra e dados suficientes.
- Backup: o ZIP existente usa SAF, valida a estrutura e restaura tabelas e vínculos. Falta inventário verificável de mídia, validação de imagens e GIFs completos, restauração das configurações de lembretes e recuperação consistente se o processo for interrompido entre Room, preferências e arquivos.
- Persistência: a migração Room de 10 para 11 adiciona `monthly_closing_plans` sem reescrever tabelas existentes. Backups de esquema até 10 restauram com a tabela vazia. Backups de esquema 11 exigem a tabela. O próximo passo é versionar as recorrências por competência e integrar a captura às telas.
- Testes: a retomada recompilou o Android e executou os 54 testes unitários da base pelo Gradle. A regressão de armazenamento cobre a captura repetida e a revisão do plano; sua execução no dispositivo continua pendente.
- A revisão do filtro do Extrato e a personalização avançada ficam fora da etapa.
