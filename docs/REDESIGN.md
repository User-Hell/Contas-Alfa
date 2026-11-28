# Redesign do Arcanum

Desenvolvimento interno em `redesign/arcanum`, a partir de `wip/parte-3` no commit `cdeefa76e74fc751365f195fbab6c3a15a7fc8ea` (0.19.0, versionCode 31).

## Primeiro incremento

| Decisão | Fonte | Implementação | Verificação |
|---|---|---|---|
| D01 | Redesign §7, Integração §3 e autorização G1 | O Extrato calcula o card com a lista exibida e sinaliza os filtros ativos. A limpeza restaura o mês. A consulta usa o domínio financeiro e não escreve dados. | `TransactionTextTest` cobre saldo mensal, filtrado e vazio. `FinancialScreensTest` cobre busca, card, rótulo e restauração. |
| D03 · recorrência | Autorização G1 | Ocorrências de fixos usam `obligationDueDate` com o dia original cadastrado. O ajuste se aplica à ocorrência de cada mês. | Fixture de dia 31 com fevereiro comum, fevereiro bissexto, abril e maio. |

O painel único de filtros, os recortes personalizados de mês e as demais mudanças do núcleo têm escopo próprio. Antes de alterar consumidores financeiros, localizar a origem canônica e registrar o teste de reconciliação. A validação integrada inclui os critérios críticos de Compras, backup, isolamento do Simulador geral e atualização assinada sobre a versão anterior.
