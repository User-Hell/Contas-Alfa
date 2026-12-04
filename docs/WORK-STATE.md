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
