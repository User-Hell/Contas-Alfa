# Arcanum — autorização G1 consolidada

O mantenedor restabeleceu a autorização G1 para implementar, testar e commitar o redesign exclusivamente em `User-Hell/Contas-Alfa`, branch `redesign/arcanum`. G0 está encerrado e D01–D12 permanecem aprovadas. Esta autorização mantém o escopo anterior. A versão oficial 0.19.0 é a referência pré-redesign. O estado vigente, os testes executados e as próximas ações ficam no [WORK-STATE](WORK-STATE.md).

## Autoridade das fontes

O [pacote Arcanum-Entrega-Work-93](https://chatgpt.com/library?file_id=libfile_bb1b5425dd288191b25acb2ff982e07a&account_id=personal) é a especificação integral, incluindo os requisitos visuais e os complementos 93. Consultar [G0-Diagnostico.md](https://chatgpt.com/library?file_id=libfile_14d2f126257881919f1e0a5af46ce45c&account_id=personal), [G0-Matriz.md](https://chatgpt.com/library?file_id=libfile_85d209a422bc819196498a581ec35374&account_id=personal), [G0-Visual.md](https://chatgpt.com/library?file_id=libfile_24771d650e708191bd9b8045caaee99d&account_id=personal) e [G0-Decisoes-e-Plano.md](https://chatgpt.com/library?file_id=libfile_8766ce3bbcd48191b4f9bceb363a16e9&account_id=personal). As resoluções abaixo prevalecem nos pontos em que solucionam ambiguidades ou conflitos de G0. As demais funcionalidades e critérios aprovados continuam obrigatórios.

## D01 — Extrato e resultado filtrado

Card de resultado, lista, subtotais e exportações usam exatamente o conjunto de lançamentos do recorte. Identificar explicitamente o resultado filtrado. Filtros não alteram registros financeiros, caixa oficial, Planejamento, Home ou indicadores do Kyu.

## D02 — Juros e modalidades

O percentual representa os juros totais sobre o principal do respectivo componente de pagamento. Preservar modalidades aprovadas e centralizar cálculos determinísticos em centavos no domínio, com resíduos distribuídos consistentemente. Evitar duplicidade de juros e contabilização do principal e do total financiado como despesas independentes.

## D03 — Recorrências e mês financeiro

Dias inexistentes usam o último dia válido, preservando a âncora original para ocorrências futuras. Dia 31 retorna ao dia 31 nos meses aplicáveis. Início do mês financeiro configurável e padrão no dia 1, alterando agrupamento e consultas pertinentes, com datas reais preservadas. Manter as convenções aprovadas de competência, fechamento e vencimento de faturas.

## D04 — Limites recorrentes e acúmulo

Distinguir limite-base, limite efetivo, gasto elegível, sobra acumulada e disponibilidade. Transportar sobra positiva entre competências consecutivas com acúmulo ativo. Excesso, interrupção da vigência e desativação interrompem o transporte correspondente. Correções históricas recalculam deterministicamente a cadeia afetada, de forma idempotente, preservando movimentos e auditoria, sem notificação retroativa. Acúmulo não constitui receita, despesa ou caixa. Margem planejada usa a base. Disponibilidade usa limites efetivos pertinentes e teto pelo caixa após reservas. Excesso de uma categoria não consome automaticamente a sobra de outra.

## D05 — Metas e distribuição

Distinguir aporte bruto, retirada e aporte líquido por competência. São transferências internas. Oferecer distribuição igualitária, proporcional ao aporte planejado e por prioridade alta/média/baixa com pesos 3/2/1. Respeitar capacidade, redistribuir excedentes entre elegíveis e manter a sobra livre. Exibir sugestões antes da confirmação atômica e idempotente, inclusive sob repetição, falha ou reinício. Resolver explicitamente o saldo antes de arquivar. Utilizar retirada e novo aporte para movimentar entre metas. Classificar ritmo com tolerância inicial de 10%, tratando histórico ausente ou insuficiente.

## D06 — Reserva e recomposição

Preservar a referência imediatamente anterior à retirada que iniciou o ciclo, inclusive em retiradas sucessivas. Recalcular cobertura com saldo real e parâmetros vigentes, tratando mudanças de objetivo explicitamente. Aporte temporário substitui o habitual durante a recuperação. Retomar planejamento habitual ao concluir. A recuperação termina quando o saldo real satisfaz a referência, independentemente do prazo estimado. Preservar histórico e conservação patrimonial. Sem simulador independente de Reserva.

## D07 — Compras e checkout combinado

Permitir múltiplos componentes sem teto artificial, inclusive cartão repetido, com IDs, valores, juros, parcelas e vínculos próprios. Considerar todos os componentes pertinentes na exposição agregada, incluindo juros, sem duplicação. Identificar a aquisição persistentemente e relacionar produtos, componentes, lançamentos e demais registros. Preservar custos históricos e dispensar associação manual de cada produto a um cartão. Distribuir fretes, descontos e resíduos deterministicamente. Produtos em várias coleções contam uma vez por aquisição. Coleções são organizacionais. Uso de metas exige seleção e confirmação explícitas. Reserva de emergência não financia automaticamente compras. Checkout transacional, atômico e idempotente sob concorrência, falha, repetição e reinício. Parcelas de cartão não são fixos independentes. Integrar os fluxos existentes de compras e conversão de simulações. Cumprir critérios críticos, especialmente Integração §16.13.

## D08 — Contratos financeiros

Distinguir realizado, previsão, disponibilidade, compromissos, crédito, recursos reservados e movimentos internos. Fixos pendentes não integram o realizado. Pagamento não duplica compromisso na previsão. Kyu usa indicadores realizados e a cascata da Home usa previsão. Fórmulas têm fonte canônica no domínio, sem duplicação em telas, ViewModels, gráficos ou mascote. Preservar contratos validados e corrigir divergências na origem.

## D09 — Diagnóstico e análises

Processamento local determinístico e explicável, sem serviços externos de IA, APIs remotas, telemetria ou processamento financeiro online. Fundamentar limiares com cenários representativos. Medir latência e memória em consultas frias e aquecidas com aproximadamente 1.000, 10.000 e 100.000 registros. Agregações pesadas ocorrem fora da thread principal.

## D10 — Simulador geral

Armazenamento e estado independentes. Snapshots versionados e imutáveis até atualização explicitamente solicitada. Simulações não escrevem em lançamentos, faturas, limites, metas, reservas ou compromissos oficiais. Compartilhar somente funções puras pertinentes. Testar isolamento em operações, falhas, reinícios e restauração. Preservar os fluxos autorizados de conversão e aquisição em Compras.

## D11 — Personalização do Kyu

Múltiplas imagens ou GIFs e frases para cada expressão. Configurações independentes de mídia e frases nos modos fixo, aleatório e sequencial. Seleção estável durante sessão e expressão, inclusive sob recomposição. Preservar fallback original, permitir recorte manual e respeitar movimento reduzido. Preservar identidade, proporções e animações do Kyu e do arco.

## D12 — Backup, restauração e exportação

Backup automático local desligado por padrão. Ao ativar, padrão semanal e retenção de cinco backups gerenciados. Frequência diária, semanal ou mensal e retenção configuráveis. Diretório via Storage Access Framework. Preservar importação de formatos anteriores quando viável. Validar e resumir conteúdo antes da confirmação da restauração, com tratamento de falha e recuperação. Incluir dados, configurações, recursos personalizados e estados persistentes previstos. Implementar CSV e PDF aprovados.

## Banco, interface e funcionamento

A possibilidade de reconstruir o Room é exclusiva desta atualização e apenas no ambiente de desenvolvimento explicitamente descartável, se tecnicamente necessária. Preservar migrações válidas, applicationId `br.com.contasalfa`, assinatura oficial, backup e restauração. Validar instalação limpa e atualização sobre a versão anterior. Dados reais exigem migrações apropriadas.

Manter Android nativo, Kotlin, Jetpack Compose e funcionamento integralmente offline. Implementar o redesign completo, incluindo as quatro composições aprovadas da Home e as especificações de Extrato, Fixos, Cartões, Planejamento, Limites, Metas, Reserva, Compras, Análises, Calendário, Simulador, Ajustes, navegação e personalização. Preservar Kyu e arco, OCR local, notificações, exportações, sugestões, privacidade e históricos. Calendário distingue realizado de projeções. Sem autenticação, PIN, biometria, telemetria ou dependências desnecessárias. As decisões visuais textuais estão aprovadas e independem de recuperar arquivos do Figma.

## Execução, teste e publicação

Ordem de dependências: fundação e contratos, Extrato/Fixos/Cartões/Planejamento/Limites, Metas/Reserva, Compras, Análises/Calendário/Simulador, Home/redesign/navegação/personalização e validação integrada. Integração visual pode avançar progressivamente. Usar a matriz e o código atual, preservar implementações válidas e trabalhar em blocos substanciais com múltiplos incrementos quando possível. Decisões técnicas ordinárias estão autorizadas. Interromper diante de bloqueio real, limite operacional, conflito material ou conclusão substancial.

Preservar testes e acrescentar cobertura de novos contratos. Distinguir testes escritos, compilados, executados e aprovados, aceite visual e validação integrada. Registrar pendências de instrumentação Android, migração, restauração, alertas, composição visual e demais critérios. 

A autorização original registrou a retomada em `dca5353`, com 73 unitários aprovados e instrumentação compilada. Esse checkpoint antecede a validação do trabalho local em Room 15. A evolução e as evidências correspondentes estão no [arquivo histórico](WORK-HISTORY.md).

Commits rastreáveis na branch dedicada, preservando o histórico. Atualizar [WORK-STATE.md](WORK-STATE.md) ao final de cada bloco substancial e usar esse documento, esta autorização e o HEAD real para futuras retomadas. Sem merge em `main`, APKs intermediários, releases ou atualizações públicas. Uma única atualização abrangente, com autorização explícita posterior, validação integrada e aceite para publicação.

## Precedência visual vigente em 05/12/2026

A autorização do mantenedor permite reconstruir integralmente a apresentação em Compose. As decisões explícitas mais recentes e os contratos aprovados do pacote 93 regem a entrega. A orientação do arquivo `Arcanum-Referencias-Visuais-Continuidade-REV2.zip` e as composições detalhadas em `Arcanum-App-Completo.html` orientam a tradução visual, com prioridade sobre as aproximações duplicadas. A referência Figma recuperada complementa Home e Extrato. As capturas do Preview documentam divergências. Preserve Kyu, a geometria do arco, os assets e as animações protegidas conforme as decisões aprovadas. A aceitação visual depende do confronto da composição renderizada.
