# Arcanum · consolidação visual

[Correções finais e prova do Calendário](final/README.md) · Abaixo está a revisão original, anterior às correções.

[CI 52066697362](https://github.com/User-Hell/Contas-Alfa/actions/runs/52066697362) · [código 81352f2](https://github.com/User-Hell/Contas-Alfa/commit/81352f253ff5089397e693974c524a0131dfdba5) · base cf9fba4 · [matriz das 45 rotas](MATRIZ.md)

**Aguardando avaliação estética.** O Calendário perdeu espaço útil. Na primeira posição, a barra flutuante cobre parte da última semana e o título do dia. A prioridade indicada pela revisão independente é compactar o resumo e representar os oito compromissos com oito segmentos.

### Escopo da validação

O CI compilou e instalou as duas versões isoladas em emulador API 35, 390 × 844, 160 dpi. Passaram os testes unitários do candidato, onze testes Compose por versão e seis testes adicionais de Compras e fatura no candidato. Os APKs temporários usaram o pacote de teste descartável. O fluxo conserva imagens, sem distribuir o APK.

A comparação recuperou 22 pares sintéticos. Os sete abaixo receberam revisão visual independente. O par da lista inicial do Extrato foi descartado da análise estética porque a base ainda mostrava carregamento. O editor e os filtros já estavam carregados. [Recuperação dos arquivos](../README.md) pelo job 160991852137. Nenhuma referência foi aprovada automaticamente.

O lote não cobre toda a suíte, TalkBack, todas as paletas ou todas as escalas. A cena ampliada a 140% continua restrita a Planejar. A matriz distingue mudanças locais de efeitos dos cabeçalhos, barras e outros componentes compartilhados.

## Reserva pelo menu

O teste abriu Compras, Ferramentas e Reserva, confirmou a rota e acionou ocultar e mostrar o saldo. Havia dois cabeçalhos no aplicativo. Agora a volta e o período ficam no topo, e privacidade e opções ficam no painel.

| Antes | Depois |
|---|---|
| ![Reserva pelo menu antes](before/reserva-menu.png) | ![Reserva pelo menu depois](after/reserva-menu.png) |

## Calendário

A cena abre a rota e seleciona o dia 18. O resumo separa recebidos e pendências. A última semana perde visibilidade no primeiro enquadramento.

| Antes | Depois |
|---|---|
| ![Calendário antes](before/calendario.png) | ![Calendário depois](after/calendario.png) |

## Simulador

O teste abre o cenário salvo. O impacto líquido precede a comparação dos totais. A diferença mensal negativa desceu para fora do primeiro enquadramento.

| Antes | Depois |
|---|---|
| ![Simulador antes](before/simulador.png) | ![Simulador depois](after/simulador.png) |

## Editar lançamento

O teste abre um lançamento do Extrato e aciona Editar. As ações ficam distintas. O valor ainda parece estático e desalinhado.

| Antes | Depois |
|---|---|
| ![Editar lançamento antes](before/rev2-extrato-editor.png) | ![Editar lançamento depois](after/rev2-extrato-editor.png) |

## Filtros do Extrato

Período, tipos e categorias receberam ícones. Os títulos perderam destaque e a faixa de categorias termina com um item parcial.

| Antes | Depois |
|---|---|
| ![Filtros do Extrato antes](before/rev2-extrato-filtros.png) | ![Filtros do Extrato depois](after/rev2-extrato-filtros.png) |

## Ajustes

Cena controlada com opções reduzidas. Os agrupamentos facilitam a busca. Aparência e Estilo dos ícones ainda compartilham a engrenagem.

| Antes | Depois |
|---|---|
| ![Ajustes antes](before/rev2-ajustes.png) | ![Ajustes depois](after/rev2-ajustes.png) |

## Histórico de compras

O total compacto abre espaço para as coleções. O rótulo Comprados ainda fica solto.

| Antes | Depois |
|---|---|
| ![Histórico de compras antes](before/aquisicoes.png) | ![Histórico de compras depois](after/aquisicoes.png) |
