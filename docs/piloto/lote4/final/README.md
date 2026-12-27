# Correções finais do lote 4

[CI original](https://github.com/User-Hell/Contas-Alfa/actions/runs/52066697362) · [CI da correção](https://github.com/User-Hell/Contas-Alfa/actions/runs/52067708717) · [código corrigido](https://github.com/User-Hell/Contas-Alfa/commit/c9a0185f9d3039953c25e7f17d298136bf783ad8)

O teste verificou que o último dia do mês e o título do dia selecionado terminam acima da barra inferior, tanto ao abrir o Calendário quanto depois de tocar no dia 18, sem rolagem. A captura mostra os oito segmentos, dois preenchidos. Para ver o restante dos detalhes diários ainda é preciso rolar.

Passaram os testes unitários, 11 testes Compose em cada versão do piloto e seis testes adicionais no candidato. O CI manteve sua base cf9fba4. Os pares abaixo usam as capturas anteriores de 81352f2 e as corrigidas de c9a0185. Emulador API 35, 390 × 844 a 160 dpi, dados sintéticos e fonte padrão nestas seis cenas. A prova do calendário cobre dezembro de 2026. Meses com seis linhas, fontes maiores e outras dimensões não foram verificados aqui.

## Calendário

| Lote 4 | Correção |
|---|---|
| ![Calendário antes](../after/calendario.png) | ![Calendário corrigido](calendario.png) |

## Diferença mensal no Simulador

| Lote 4 | Correção |
|---|---|
| ![Diferença mensal no Simulador antes](../after/simulador.png) | ![Diferença mensal no Simulador corrigido](simulador.png) |

## Valor editável

| Lote 4 | Correção |
|---|---|
| ![Valor editável antes](../after/rev2-extrato-editor.png) | ![Valor editável corrigido](rev2-extrato-editor.png) |

## Categorias em várias linhas

| Lote 4 | Correção |
|---|---|
| ![Categorias em várias linhas antes](../after/rev2-extrato-filtros.png) | ![Categorias em várias linhas corrigido](rev2-extrato-filtros.png) |

## Aparência e Estilo dos ícones

| Lote 4 | Correção |
|---|---|
| ![Aparência e Estilo dos ícones antes](../after/rev2-ajustes.png) | ![Aparência e Estilo dos ícones corrigido](rev2-ajustes.png) |

## Comprados dentro do resumo

| Lote 4 | Correção |
|---|---|
| ![Comprados dentro do resumo antes](../after/aquisicoes.png) | ![Comprados dentro do resumo corrigido](aquisicoes.png) |
