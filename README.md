# Arcanum

Organizador financeiro pessoal para Android. Usa Kotlin, Compose, Room e armazenamento local. Os cálculos, comentários do Gojo e lembretes operam offline. O pacote oficial é `br.com.contasalfa`.

## Como os valores são contabilizados

- **Saldo real** usa a data em que a entrada ou a despesa foi efetivamente registrada. Pagamentos parciais afetam o saldo pelo valor de cada movimento. Uma quitação encerra a obrigação pelo valor efetivo e mantém a referência originalmente planejada.
- **Saldo previsto** soma ao saldo real as entradas previstas ainda em aberto e deduz as obrigações não quitadas da competência selecionada. Uma conta de novembro paga em dezembro aparece no realizado de dezembro. A conta resolvida deixa de estar em aberto em novembro.
- **Valor comprometido** inclui as obrigações em aberto do período e as anteriores ainda sem solução na visão atual. Essas obrigações mais antigas são deduzidas do dinheiro disponível agora. Elas continuam na própria competência para o saldo previsto e a distribuição do plano, sem cópias nos meses seguintes.
- **Margem livre planejada** compara a renda total planejada com fixos, demais obrigações, meta de economia e limites do dia a dia. As reservas do planejamento não geram lançamentos. Uma reserva efetiva reduz o dinheiro disponível uma vez e abate a meta a cumprir.
- **Quanto posso gastar** usa o saldo realizado para estimar quanto pode ser gasto agora e mostra separadamente a projeção com entradas ainda previstas. Quando há limites de categorias, só as despesas avulsas da categoria consomem seu limite. Parcelas e contas já comprometidas ficam fora desse consumo.
- O arco e o estado do Gojo se baseiam na realização. Os comentários podem mencionar pendências, vencimentos e metas mesmo quando o humor está bom.

Cada competência de uma obrigação tem identidade própria. Os movimentos da mesma obrigação, competência e data são editáveis. Registrar novamente nessa data atualiza o movimento em vez de duplicá-lo. Para pagar ou receber uma diferença com encerramento, use **Quitação**. Para deixar o restante em aberto, use **Parcial**. Uma obrigação passa a atrasada no dia seguinte ao vencimento.

## Desenvolvimento

Use JDK 17, Gradle 8.13, Android SDK 36 e Build Tools 35.0.0. O Gradle usa o arquivo PKCS12 apontado por `ARCANUM_KEYSTORE` e a senha de `ARCANUM_KEYSTORE_PASSWORD`, com alias `arcanum`. O build oficial valida a impressão digital do certificado. Mantenha a chave e a senha em armazenamento privado.

```text
gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

O trabalho da G1 está em `redesign/arcanum`. **Validação do redesign** compila e roda os testes com uma chave descartável exclusiva de CI. **Android APK** acompanha `main`. A release oficial mais recente é [v0.19.0](https://github.com/User-Hell/Contas-Alfa/releases/tag/v0.19.0). O estado da branch e os logs de validação estão no [WORK-STATE](docs/WORK-STATE.md). Para instalar a versão publicada, siga [Atualizar no celular](docs/ATUALIZAR_NO_CELULAR.md).

A assinatura fixa é compatível com as Releases oficiais assinadas desde a 0.14.0. APKs de teste podem usar outros certificados. Se a instalação existente recusar uma atualização, preserve os dados e verifique o certificado da cópia instalada. O utilitário `tools/Migrar-Arcanum.py` consegue exportar um ZIP de instalações de teste legadas que aceitam `adb run-as`. O app também oferece exportação e importação em **Ajustes → Dados**.

## Documentação

- [Arquitetura](docs/ARQUITETURA.md) e [mapa de investigação](docs/MAPA.md).
- [Primeiros 30 minutos](docs/PRIMEIROS_30_MINUTOS.md), [tutoriais](docs/TUTORIAIS.md) e [manutenção](docs/MANUTENCAO.md).
- [Decisões da G1](docs/G1-AUTHORIZATION.md), [matriz de critérios](docs/G1-MATRIZ.md) e [evidências de Compras](docs/G1-COMPRAS-D07.md).

## Imagens do Gojo

Use PNG, WebP ou JPG em `app/src/main/res/drawable-nodpi/`, uma imagem por nome. Em Ajustes, também é possível personalizar o mascote e usar GIFs.

| Nome sem extensão | Expressão |
| --- | --- |
| gojo_confiante | Confiante |
| gojo_serio | Sério |
| gojo_seis_olhos | Seis Olhos |
| gojo_machucado | Machucado |
| gojo_decepcionado | Decepcionado |
