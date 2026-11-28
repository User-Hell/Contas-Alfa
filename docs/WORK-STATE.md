# Estado do redesign do Arcanum

## Checkpoint

- Branch `redesign/arcanum`, base de código `dca5353455d31673440ad25990053dd6640cd89b`.
- Base funcional consolidada: painel e recortes do Extrato, crédito e histórico anual de Cartões, limites recorrentes com acúmulo e prévia, periodicidade de fixos de mensal a anual e regras de domínio de Metas/Reserva. Consulte [REDESIGN.md](REDESIGN.md) para os detalhes e lacunas.
- Última validação recuperada da base: 73 unitários aprovados e testes instrumentados compilados. A execução instrumentada desse bloco permanece pendente.

## Trabalho local a consolidar

A cópia local contém Room 15, contas de Metas/Reserva, movimentos internos, distribuição em lote, histórico e integração com backup. A evidência da base antecede esse trabalho. Preservar o conteúdo local e verificar sua divergência em relação ao HEAD antes de qualquer edição.

## Próxima ação

Executar a validação disponível de Room 15, lote atômico, repetição sem duplicação, histórico, conservação patrimonial, recomposição, migração e restauração. Registrar evidências separadas para testes compilados e executados. Consolidar os resultados e alterações válidas. Preservar pendências de execução no Android, migração/restauração instrumentadas, alertas por limiar, composição visual e demais itens na matriz. Avançar nos contratos de Metas/Reserva e Compras conforme as dependências.

## Fontes

[Autorização G1](G1-AUTHORIZATION.md), [pacote Arcanum-Entrega-Work-93](https://chatgpt.com/library?file_id=libfile_bb1b5425dd288191b25acb2ff982e07a&account_id=personal), [G0 diagnóstico](https://chatgpt.com/library?file_id=libfile_14d2f126257881919f1e0a5af46ce45c&account_id=personal), [G0 matriz](https://chatgpt.com/library?file_id=libfile_85d209a422bc819196498a581ec35374&account_id=personal), [G0 visual](https://chatgpt.com/library?file_id=libfile_24771d650e708191bd9b8045caaee99d&account_id=personal) e [G0 decisões e plano](https://chatgpt.com/library?file_id=libfile_8766ce3bbcd48191b4f9bceb363a16e9&account_id=personal).
