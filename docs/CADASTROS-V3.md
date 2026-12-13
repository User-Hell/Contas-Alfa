# Cadastros v3

## Estado anterior à mudança

Referência de código: `b4b2dfc` (Arcanum 0.20.0).

| Área | Já presente no HEAD |
| --- | --- |
| Gaveta | Modal à esquerda, scrim, fechamento por toque externo, grade 2×2, seleção e rotas reais. |
| Extrato | Ícone de exclusão e ícone padrão de categoria em parte das linhas. |
| Cadastros | Formulários funcionais por módulo, persistência real e categoria de lançamento opcional. |
| Crédito | Compra por cartão e pagamento real de fatura. O cadastro de compra em cartão limita a 24 parcelas. |
| Dados | Limpeza do cache, restauração de ZIP e redefinição financeira com uma confirmação. |

## Comparação com arcanum-cadastros-v3.html

O HTML foi usado para ler os estados, as opções e as medidas. A tabela registra diferenças identificadas no código Android. Confirmação visual em emulador é indicada separadamente pelo CI.

| Tela | Diferença em relação ao HTML |
| --- | --- |
| Gasto/Receita | A data alternativa vira uma pergunta com data validada. Cartão exige escolher um cartão existente. A categoria vem do cadastro e do orçamento real. O nome é opcional. |
| Imprevisto | O atalho fica na primeira pergunta de Gasto/Receita. Retirada da Reserva e gasto são salvos e desfeitos juntos. |
| Receita recorrente | A primeira ocorrência quinzenal é ancorada na competência selecionada. O calendário trata meses sem o dia 29, 30 ou 31. |
| Conta fixa | Há acesso ao cadastro avançado para configuração de valores variáveis, parcelas, categorias e outras frequências. |
| Assinatura | As escolhas Pix e Cartão usam a descrição do meio de pagamento do cadastro de fixos. |
| Cartão | A prévia usa o nome e o limite preenchidos e omite dígitos fictícios. Limite ideal e matiz livre estão no editor avançado. |
| Compra no cartão | Os cartões vêm da carteira. O lançamento usa a data atual. O cadastro direto aceita até 60 parcelas e a finalização da lista preserva seu limite anterior de 24. |
| Pagar fatura | Total e Outro valor usam o saldo real da fatura. O modelo não guarda o mínimo emitido pelo banco. Esse valor pode ser informado em Outro valor. Histórico, data retroativa e correções seguem em opções avançadas. |
| Limite | O domínio controla por competência. O cadastro oferece o mês selecionado ou recorrência mensal. A opção semanal do protótipo está pendente. |
| Meta | Prazos usam a competência selecionada. O plano de aporte continua editável separadamente. A estimativa mensal do resumo não cria um aporte automático. |
| Movimentar meta | Usa apenas metas reais que não estejam arquivadas. Desfazer verifica se o movimento ainda é o último da meta. |
| Reserva | A origem acompanha a operação real de aporte ou retirada. Desfazer preserva o estado anterior de recomposição. |
| Ajustar plano | Pendente. O editor existente usa renda, contas e cartões registrados e permite ajustar a meta de economia. Os quatro percentuais do HTML exigem uma regra de persistência e de precedência frente aos compromissos reais. |
| Compra | A coleção é opcional e a vinculação ocorre na mesma transação da criação. Informações extras seguem no editor do produto. |
| Hipótese do simulador | Os meses vêm da referência do cenário. A hipótese simples usa o ajuste pontual do simulador. Aquisições estruturadas e recorrências têm editores dedicados. |
| Novo cenário | O horizonte selecionado recorta gráficos e comparações. O backup v8 aceita o campo opcional e cenários anteriores usam 12 meses. |
| Coleção | Ícones usam os cinco identificadores que o catálogo atual já aceita. A grade mostra ícones de linha. |
| Categoria | Nome, ícone e cor são persistidos como apresentação da categoria, no dado de preferências já usado por limites. |
| Gaveta | Mantém atalhos extras de Ferramentas e seções recolhíveis. Cartões, Fixos, Limites, Metas e Reserva usam resumos reais quando há dados. |
| Extrato e exclusão | Ícones de linha substituem os sinais de texto e usam a categoria configurada quando disponível. A confirmação existente foi preservada. |
| Dados e aplicativo | FINANCE e ALL_LOCAL exibem uma segunda confirmação antes de chamar a rotina existente de redefinição. |
