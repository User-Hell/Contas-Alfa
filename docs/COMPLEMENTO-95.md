# Complemento 95 — estado na base

Base auditada antes das alterações: `7ea1abf21dc2c824f8f1cad3ace4bf61d5718b48`.
O HTML anexado nesta rodada tem o mesmo SHA-256 da referência anterior.

| ID | Estado na base |
| --- | --- |
| C-01 | Componente partilhado com cabeçalho, barra, uma pergunta e rodapé fixo. F-13 e caminhos avançados ainda usam formulários próprios. |
| C-02, C-03, C-07 | Escolhas em linhas com avanço automático, teclado em centavos com nove dígitos e CTA de 56dp com Pular. |
| C-04 | Grade 1–31 nos cinco campos pedidos. |
| C-05 | Seletor 64dp/84sp nas parcelas; percentuais ainda sem cadastro. |
| C-06 | Campo sublinhado de 30sp; falta confirmar pelo Enter. |
| C-08 | Limpeza em escolhas de lista, ícones e cores; falta nas escolhas de dia. |
| C-09 | Resumo editável, revalidação e impactos reais já integrados. Falta destacar o nome nos fluxos sem valor. |
| C-10 | Sucesso e desfazer real; falta animação do ícone. |
| F-01 a F-07, F-10 a F-12, F-14, F-15, F-17 e F-18 | Cadastros principais usam o fluxo unificado. |
| F-08 | Total e Outro valor ligados à fatura real. Falta Mínimo com fonte confiável. |
| F-09 | Limite mensal integrado. Falta semanal. |
| F-13 | Distribuição de percentuais sem fluxo ou persistência definida. |
| F-16 | Cenário tem fluxo e horizonte persistido. As opções são 3, 6 e 12; o complemento pede 6, 12 e 24. |
| R-01 a R-04 | Pix/Cartão, parcelas até 60 e opcionais ligados aos cadastros. Receita sem pagamento/parcelas. |
| R-05 | Exclusão de finanças requer duas confirmações. |
| M-01 a M-05 | Gaveta, destinos e resumos reais integrados. Ferramentas e seções recolhíveis diferem da referência. |
| I-01 a I-03 | Ícones compartilhados na gaveta, barra, categorias do Extrato e exclusão. Ainda há ícones e indicadores textuais fora do conjunto dentro do cadastro. |

A auditoria acima é do código; o CI anterior capturou cinco estados do cadastro de gasto.

## Alterações nesta rodada

- F-13 aplica as quatro porcentagens ao previsto oficial na competência selecionada. Entradas realizadas, obrigações, disponibilidade de caixa e arco continuam derivados dos registros.
- F-09 mantém duas regras independentes. O valor semanal acompanha segunda a domingo e aparece no painel de limites e no impacto do cadastro de gasto da semana atual.
- F-08 oferece Mínimo após informar o valor em Corrigir fatura. Movimentos já registrados reduzem o restante do mínimo.
- F-16 oferece 6, 12 e 24 meses. Cenários antigos de 3 meses continuam válidos.
- C-06, C-08, C-09 e C-10 receberam confirmação pelo teclado, limpeza na grade, destaque do nome e animação do sucesso.
- A seção Ferramentas continua após Organização e Inteligência, conforme a decisão do proprietário.
- Plano, mínimo e limite semanal usam preferências incluídas nos backups desta versão. O schema Room permanece no 29.

### Diferenças visuais deliberadas

- C-04 usa até sete colunas. Em visores estreitos, reduz a quantidade de colunas para manter os alvos de 48 dp, conforme a decisão do proprietário.
- F-08 usa o mínimo preenchido para cada cartão e competência. Quando não foi informado, mostra Total e Outro valor.
- F-09 preserva as modalidades mensais já disponíveis e acrescenta o período semanal.
- M-05 mantém Ferramentas antes de Ajustes. A marca, tipografia e ícones da gaveta seguem a referência.
- As opções avançadas continuam acessíveis para operações com campos adicionais. As imagens automatizadas desta revisão cobrem gasto, abertura do plano e gaveta.
