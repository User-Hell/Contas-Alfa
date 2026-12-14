# Estados vazios e categorias

Base revisada: `516d518` (Arcanum 0.20.1).

| Já existia na base | Tratamento |
| --- | --- |
| Cadastro em etapas e menu lateral do Complemento 95 | Reutilizados pelos botões novos. |
| Troca de abas após abrir Backup e restauração | Correção e teste reaproveitados. |
| Separação de receitas no cálculo de limites | `categorySpending` já exige despesas. Foi acrescentado um teste para receita legada com o mesmo nome. |
| Campo decimal com teclado Android e seletor de cartões com HSV | Ambos reaproveitados. |
| Agrupamento de nomes equivalentes no filtro de Compras | Mantido. |
| Carregar mês de exemplo | A ação anterior gravava no banco ativo. A branch retira a ação enquanto a demonstração isolada estiver pendente. |

A receita nova não solicita categoria. O cadastro em etapas filtrava a seleção pela lista de despesas. O editor permitia texto livre, aceitar categoria sugerida pelo histórico e conservar uma categoria de gasto ao trocar o tipo para receita. Receitas antigas mantêm a categoria ao editar. Backups podem reintroduzir registros históricos legítimos. A quantidade existente depende do banco do usuário e pode ser consultada por comparação dos nomes com o catálogo de categorias de despesa. Não foi feita migração. Recomenda-se revisar os casos encontrados antes de alterar qualquer registro.

A branch usa APK de teste com pacote separado e CI sem etapa de publicação.

## Demonstração isolada

Em Ajustes → Dados e aplicativo, o interruptor abre uma atividade privada no processo :demo.
A sessão usa Room em memória, DataStores em memória e contexto de armazenamento separado para
serviços auxiliares. Backup manual, restauração, exportação CSV/PDF, edição de mídia do Kyu e
notificações financeiras ficam indisponíveis durante a sessão. Sair e apagar encerra apenas
o processo de demonstração. A navegação e as competências usam 16/12/2026 como data de referência
da sessão. Na atividade principal, a data continua vindo do relógio do dispositivo.

O conjunto inicial usa outubro a dezembro de 2026. Contém 24 lançamentos avulsos, quatro fixos,
receita recorrente, três assinaturas, dois cartões, cinco limites, três metas, reserva com aportes,
seis produtos, duas coleções e dois cenários.
