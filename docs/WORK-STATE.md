# Estado operacional do Arcanum

| Referência | Estado |
|---|---|
| Branch | [`redesign/arcanum`](https://github.com/User-Hell/Contas-Alfa/tree/redesign/arcanum), retomada de `8afbec1`. |
| Checkpoint funcional aprovado | `d0241ac`. Compilação, unitários e 128/128 instrumentados aprovados no [CI 48902051056](https://github.com/User-Hell/Contas-Alfa/actions/runs/48902051056). |
| Checkpoint da retomada | `8afbec1`, [CI 47456476762](https://github.com/User-Hell/Contas-Alfa/actions/runs/47456476762), 133 unitários e 116/116 instrumentados. |
| Persistência | Room 29, ZIP v2 e cenários v8. [Proveniência dos schemas](ROOM-SCHEMAS.md) |
| Workspace | A pasta inicial não tinha checkout Git nem patches recuperáveis dos módulos. Os commits foram registrados no repositório remoto. |

## Bloco REV2 com validação funcional

O bloco REV2 em `76bbeae` recompõe a central de Análises e separa seus modos, reorganiza a lista e a criação de cenários, introduz o gráfico de margem previsto em Projeções, separa superfícies de Backup e agrupa Ajustes, Fixos e Assinaturas. [CI 48720373762](https://github.com/User-Hell/Contas-Alfa/actions/runs/48720373762) aprovou a compilação, os unitários e 123/123 instrumentados na primeira execução. O aceite visual e a cobertura integral dos subfluxos permanecem abertos.

## Complementos para o Preview 2

Assinaturas `859e3e1` ganhou barra proporcional, legenda e lista integrada. Fixos mostra quantidade ativa e custo mensal equivalente. Aparência `7fbff60` edita as duas variantes no modo Sistema. Home `606f3ba` compartilha a grade responsiva entre o editor e a tela principal. A captura de Assinaturas no [CI 48722824425](https://github.com/User-Hell/Contas-Alfa/actions/runs/48722824425) mostrou o resumo, a barra, a legenda, o filtro e o início da lista em 320 × 640, com um serviço ativo. Faltam o confronto com vários serviços e cobrança próxima, outras configurações de tela e a revisão dos fluxos restantes antes de declarar o Preview 2 pronto.

O [CI 48723002451](https://github.com/User-Hell/Contas-Alfa/actions/runs/48723002451) executou 125 instrumentados e registrou 1 falha no teste novo de Aparência ao confirmar a folha. `1385507` passou a rolar até o botão e verificar sua visibilidade antes de tocar. [CI 48724268618](https://github.com/User-Hell/Contas-Alfa/actions/runs/48724268618) aprovou compilação, unitários e 125/125 instrumentados em `1385507`.

## Build do Preview 2

O checkpoint `b28d624` passou na compilação, nos unitários e nos 125/125 instrumentados. O [CI 48727379473](https://github.com/User-Hell/Contas-Alfa/actions/runs/48727379473) gerou, verificou e instalou o Preview 2 (`br.com.contasalfa.preview`, `0.19.0-preview.2`). A entrega falhou na etapa Upload Preview 2 por cota de artefatos do GitHub Actions. O build é isolado e usa chave temporária de CI. A cobertura de Assinaturas compara dois serviços ativos e distingue o custo da legenda do valor da cobrança. As tentativas [48726673644](https://github.com/User-Hell/Contas-Alfa/actions/runs/48726673644) e [48726749024](https://github.com/User-Hell/Contas-Alfa/actions/runs/48726749024) falharam na compilação por acesso a campo ausente no modelo de assinatura, retirado no checkpoint aprovado.

## Reconstrução após a rejeição do Preview 2

O mantenedor rejeitou a fidelidade visual do Preview 2 e determinou a reconstrução das composições pela especificação 93 e pela REV2. `0e2bc3b` recompôs os acessos de Ajustes e separou Backup de Dados e aplicativo. `51054cc` introduziu o horizonte tracejado em Projeções e `70656c7` adicionou minigráficos aos quatro indicadores de Análises. Em `3067f4d`, a captura Android escura em 320 × 640 mostrou a correção do resumo verde e das duas ações de Backup e das colunas positivas verdes em Projeções. As capturas também mostram que a densidade ainda diverge: a automação fica abaixo da primeira tela, falta o botão de voltar da referência e o cabeçalho de Projeções repete o título. Faltam os estados preenchidos de Backup, os subfluxos completos de Ajustes e os gráficos restantes de M09/M10. O [CI 48846740066](https://github.com/User-Hell/Contas-Alfa/actions/runs/48846740066) aprovou 127/127 instrumentados. O bloco não recebeu aceite visual integral.

## Projeções M10

`67d660f` introduziu o corredor expansível e transferiu o percentual de comprometimento para o domínio. `a60a2c2` trouxe a agenda individual de parcelas. `0134074` permitiu sobrescrever cinco fontes de uma competência em memória. `cb57f1e` adicionou a economia de Metas e Reserva a partir de saldos reais, condicionada à margem disponível após o plano mensal. `d0241ac` cobre em testes unitários o isolamento das premissas e parcelas que continuam além do recorte. [CI cumulativo 48902051056](https://github.com/User-Hell/Contas-Alfa/actions/runs/48902051056).

Comparação com captura Android dos novos subfluxos e aceite visual seguem em aberto. A projeção de economia trata os aportes das contas como hipóteses adicionais ao plano mensal, sem modificar registros.

## Reconstrução estrutural com capturas REV2

- **Implementação** — Base `3752f78`. Extrato, Cartões, Planejar e Limites em `75cf829`; movimentações de Metas/Reserva e carrinho/filtros de Compras em `93b03a9`; rótulo restaurado em `baa5d1e`. Seguiram Análises `ffe847e`, Projeções e Simulador `e92f246`, Calendário `230d26d`, Fixos `70fe799`, Ajustes e Backup `3dc8d47`, Home `9dbbf89` e correções de Reserva e Projeções em `02c3c4f`.
- **Validação funcional** — [CI 48861480615](https://github.com/User-Hell/Contas-Alfa/actions/runs/48861480615) passou na compilação e nos unitários e registrou 127/128 instrumentados. A única falha foi a mudança do rótulo de revisão do carrinho filtrado. O rótulo foi restaurado em `baa5d1e`. [CI 48864321472](https://github.com/User-Hell/Contas-Alfa/actions/runs/48864321472) e [CI 48893459871](https://github.com/User-Hell/Contas-Alfa/actions/runs/48893459871) aprovaram 128/128 instrumentados. Os CIs 48893786326 e 48894056778 também passaram com 128/128, após Calendário e Fixos. O CI 48894463323 registrou 127/128. A nova verificação do Sankey passou até a seleção e o percentual, mas a troca para seis meses, feita depois de rolar, não mostrou o estado esperado. `8ce8187` verifica os horizontes enquanto a faixa está visível e preserva a seleção e o percentual do Sankey no mesmo teste. O [CI 48896267280](https://github.com/User-Hell/Contas-Alfa/actions/runs/48896267280) aprovou a compilação, os unitários e os 128/128 instrumentados em `8ce8187`.
- **Comparação visual** — Extrato pela aba real em Android 320 × 640, com correção do ano duplicado confirmada. A edição abriu como folha. Descrições e categorias longas ainda quebram em largura estreita. A captura da Reserva revelou quebra monetária no saldo e Projeções repetia o título no topo. As capturas de `02c3c4f` confirmaram ambas as correções e mostraram o anel de fatura no Analítico e a automação acima do inventário de Backup. A matriz distingue a evidência de cada composição dos subfluxos ainda abertos.
- **Aceite** — A etapa de aceite visual integral permanece aberta. O pacote 93 continua normativo e os PNGs renderizados servem como evidência da interpretação REV2.

## Entregas

- **D12** — `b26af6a` adicionou ocupação por grupo, limpeza seletiva de temporários e redefinições de preferências, finanças e dados locais, com oferta de backup e recuperação da operação. O [CI 47569717643](https://github.com/User-Hell/Contas-Alfa/actions/runs/47569717643) verificou os três escopos, preservação do catálogo, restauração por ZIP e cache recente, com 118/118 instrumentados.
- **REV2** — `94084aa` consolidou tokens, filtros, barra inferior e folhas. Extrato `f262260`/`80679ec`, Home e Drawer `078699a`, Planejar `9f6d458` e primeira composição de Cartões `087bab5` reutilizam operações e valores do domínio. A geometria e as animações protegidas do arco foram preservadas. O [CI 47570999229](https://github.com/User-Hell/Contas-Alfa/actions/runs/47570999229) aprovou 118/118 no checkpoint da Home.
- **Cartões** — `2a6b8cb` reuniu composição, lançamentos, correção e acesso aos pagamentos da fatura em uma folha dedicada. O editor de cartão ganhou prévia ao vivo, seis cores e ajuste de matiz. A captura confirmou a hierarquia geral e o contraste do resumo após `925bf5b`. As variações de dados, a separação dos demais blocos e o aceite visual integral permanecem abertos.
- **Estabilidade** — `ee934a4` resolveu a seleção ambígua na Reserva e passou com 123/123 no [CI 48715191714](https://github.com/User-Hell/Contas-Alfa/actions/runs/48715191714). `7ccd1cb` reforçou D10 com comparações intermediárias do estado oficial durante o ciclo de vida e o backup dos cenários.
- **Últimos blocos** — Cartões `3700952` (referência de crédito, parcelas e histórico), Limites e navegação `8cf1932`, Metas e Reserva `3a2c744`, revisão e confirmação de Compras `670b160` e quatro modos do Calendário `7bfb2bc`. O CI consolidado validou as regressões automatizadas. O aceite visual dessas composições continua aberto.
- **Evidência visual** — Extrato e início de Planejar comparados com M02/M04 em Android 320×640, mdpi, fonte 1,0. O topo da Home e as áreas inferiores dos quatro presets foram capturados em estado vazio. A carteira e a fatura foram comparadas com M03 com dados sintéticos. A captura de Planejar usa competência vazia. Os subfluxos e as variações de tema, tamanho, fonte e dados seguem na [matriz](G1-MATRIZ.md).
- **Falhas intermediárias** — Testes de baixa parcial, navegação para registros de Planejar e seleção do valor da fatura exigiram ajustes de interação ou de seleção semântica. Resultados, análises e capturas no [WORK-HISTORY](WORK-HISTORY.md).

## Próximas ações e portões

1. Completar os subfluxos e estados ainda abertos na matriz visual. Em M10, confrontar Gantt, corredor, economia e premissas nas composições Android preenchidas.
2. Manter as decisões pendentes de Fixos (transição de periodicidade com movimentos), Planejar (rateio) e Reserva (atribuição de pagamentos parciais às parcelas). Em D09, registrar a limitação de origem extraordinária e completar evidências de novos diagnósticos conforme a matriz.
3. Exercitar Compras §16.13, invariância oficial de D10, notificações com processo ausente, navegação Compose e backup SAF sob revogação ou interrupção. No PDF, conferir descrições extensas, paginação, valores grandes e reconciliação do recorte do Extrato.
4. Medir D09 em Room persistente, tela renderizada, carga fria e quente e consumo de memória. A medição existente usou Room em memória e excluiu renderização.

[Decisões e precedência](G1-AUTHORIZATION.md) · [Matriz G1](G1-MATRIZ.md) · [Compras §16.13](G1-COMPRAS-D07.md) · [WORK-HISTORY](WORK-HISTORY.md)

## Distribuição de previews

O job `publish-preview` em `.github/workflows/redesign-validation.yml` é a rota de distribuição dos APKs de preview. Na branch `redesign/arcanum`, use o marcador `[publish-preview]` no commit de distribuição após fixar no job o SHA completo já validado, uma tag de preview expressamente autorizada, a versão e o título. O checkout usa esse SHA. O job verifica assinatura de teste, pacote, versão, instalação e SHA-256, envia diretamente os dois arquivos a uma pré-release e mantém a release oficial como latest. A permissão de escrita fica no job de publicação. A chave temporária de cada build não atualiza instalações de previews com outro certificado. Nenhuma suíte completa é repetida em um commit exclusivamente de distribuição.

A distribuição ainda depende da criação da tag `v0.19.0-preview.2` em `b28d62473af30e4142291708672fb8e941c783bb` por uma credencial autorizada a referenciar revisões que alteram workflows. O [job 48734734543](https://github.com/User-Hell/Contas-Alfa/actions/runs/48734734543) recompilou, verificou a assinatura, o pacote, a versão, o SHA-256 e instalou o APK, mas recebeu HTTP 403 de GitHub Releases. A tentativa de criar a tag explicitamente no [job 48736941281](https://github.com/User-Hell/Contas-Alfa/actions/runs/48736941281) confirmou a exigência de permissão `workflows` para o GitHub App. Com a tag exata existente, é possível reexecutar o job de publicação sem repetir a suíte. A release oficial latest segue em `v0.19.0`.
