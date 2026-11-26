# Parte 3 — ponto de retomada

Base: Arcanum v0.18.0. Esta branch contém um primeiro recorte de domínio, sem integração com telas.

- Fechamento: `MonthlyClosing.kt` adapta `MonthlyBudget` para comparar planejamento original, revisão e execução. O original é opcional para evitar fabricar histórico anterior à captura. A despesa planejada soma obrigações e orçamento do dia a dia. A reserva realizada é mostrada separadamente. O saldo final conserva a definição de saldo real. Falta persistir a captura inicial, ligá-la ao Histórico e mostrar categorias e ocorrências.
- Transição: continuar usando a competência original para a obrigação e a data efetiva para o caixa. Sem transportar saldo, inventar receitas ou copiar metas. O domínio atual apresenta atrasados do mês anterior junto às obrigações atuais em aberto. Não somar esse valor novamente no mês de origem.
- Histórico de fixos: aproveitar ocorrências, ajustes e pagamentos existentes. Falta versionar o modelo recorrente por competência para que um reajuste não altere competências anteriores. Projetar apenas quando houver regra e dados suficientes.
- Backup: o ZIP existente usa SAF, valida a estrutura e restaura tabelas e vínculos. Falta inventário verificável de mídia, validação de imagens e GIFs completos, restauração das configurações de lembretes e recuperação consistente se o processo for interrompido entre Room, preferências e arquivos.
- Primeiro passo de integração: definir a captura persistente do planejamento e o versionamento de recorrências, com migração não destrutiva. Só então ligar telas e estender o manifesto do backup com as tabelas novas.
- Testes: executados 15 testes JUnit de domínio, incluindo 2 novos. A suíte Android/Gradle completa não rodou nesta etapa. Em modo offline faltou resolver o plugin Android Gradle 8.13.2.
- A revisão do filtro do Extrato e a personalização avançada ficam fora da etapa.
