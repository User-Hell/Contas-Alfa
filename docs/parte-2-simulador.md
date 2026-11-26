# Parte 2 — simulador de compras

O domínio de simulação recebe preço à vista, modalidade, entrada e meses. O resultado contém principal, pagamentos, encargos e impacto por mês. O cálculo é puro, sem acesso a Room ou ao saldo. O impacto compara o custo com a margem livre já calculada por mês. Mês ausente retorna margem desconhecida, enquanto margem zero continua sendo um valor conhecido.

No sistema Price, usa-se taxa mensal efetiva e primeira parcela ao fim de um período. O mês informado define a distribuição no calendário. Diferenças entre o mês da entrada e o mês da primeira parcela não geram capitalização adicional nesta simulação. Tarifas não informadas não são incorporadas. A soma teórica das prestações é arredondada uma vez, em centavos, com HALF_UP. A divisão reaproveita a rotina de crédito e distribui os centavos restantes entre as primeiras prestações. Não são criadas parcelas de zero centavos.

No total manual, o valor informado corresponde à soma das parcelas e a entrada é adicionada separadamente. O ajuste negativo representa desconto. À vista, existe apenas um pagamento no mês informado. A entrada integral produz o mesmo resultado, sem parcelas.

Validação desta etapa: seis testes JUnit em JVM cobrem modalidades, datas na virada do ano, centavos, descontos, entradas inválidas e margem desconhecida. Persistência, conversão, telas, projeção plurimensal e calendário ampliado aguardam integração.
