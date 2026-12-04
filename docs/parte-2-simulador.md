# Parte 2 — simulador, projeções e calendário

> Registro histórico da Parte 2. Para o simulador geral da G1, consulte a [matriz vigente](G1-MATRIZ.md) e o [mapa do código](MAPA.md).

## Domínio do simulador

`PurchaseSimulation.kt` recebe preço à vista, modalidade, entrada e meses. O resultado contém principal, pagamentos, encargos e impacto por mês. O cálculo é puro. As margens vêm do domínio financeiro existente e são desconhecidas nos meses sem informação suficiente.

No sistema Price, usa-se taxa mensal efetiva e primeira parcela ao fim de um período. O mês informado define a distribuição no calendário. Uma diferença entre o mês da entrada e o mês da primeira parcela não gera capitalização adicional na simulação. Tarifas não informadas ficam fora do cálculo. A soma teórica das prestações é arredondada uma vez, em centavos, com HALF_UP. A divisão reaproveita a rotina de crédito e distribui os centavos restantes entre as primeiras prestações. Valores pequenos que exigiriam parcelas de zero centavos são rejeitados.

No total manual, o valor é a soma das parcelas. A entrada é acrescentada separadamente. Um ajuste negativo é desconto. À vista e com entrada integral, existe um único pagamento.

## Persistência

`PurchaseSimulationStorage.kt` serializa a modalidade, o valor e as datas. `ShoppingRepository.convertSimulation` registra em uma transação Room o pagamento inicial confirmado, as obrigações futuras e o resultado da conversão. Como o simulador recebe meses, as obrigações usam o último dia do mês para vencer. Cada parcela conserva seu valor em centavos e pode ser liquidada individualmente. Repetir a confirmação devolve o resultado já registrado.

## Projeção e calendário

`FinanceRepository` lê o saldo, as obrigações e as faturas no mesmo snapshot. `FinancialProjection.kt` usa o domínio financeiro existente e representa a ausência de dados sem repetir a renda do mês atual. `FinancialCalendar.kt` produz eventos de vencimento e de pagamento, com acesso pelos fluxos existentes. Parcelas cobertas por faturas aparecem como referência à fatura, sem segunda saída.

Os testes do simulador e projeção rodam no JVM. Os testes de integração com Room e os fluxos Compose rodam com a instrumentação Android. A publicação usa testes instrumentados compilados para a variante release ao validar o APK oficial.
