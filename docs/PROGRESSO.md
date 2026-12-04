# Publicações e evolução do Arcanum

## Última publicação oficial

A última release publicada é [v0.19.0](https://github.com/User-Hell/Contas-Alfa/releases/tag/v0.19.0), publicada em 27/11/2026 às 21h03 (São Paulo). A configuração da tag usa `versionCode` 31 e applicationId `br.com.contasalfa`. O asset é `Arcanum.apk`, com 95.704.486 bytes. O digest SHA-256 registrado pelo GitHub é `4a018acb2376ba2f0977e4f4a13bd2ec8fa39374a128f0fe056dda883771289e`. O pacote é `br.com.contasalfa` e o versionCode é `31`. Consulte as [notas de 0.19.0](releases/0.19.0.md) e o [guia de atualização](ATUALIZAR_NO_CELULAR.md).

A G1 desenvolve o redesign em `redesign/arcanum`. A versão padrão no Gradle ainda é `0.19.0`/`31`. O [estado atual e os resultados de CI](WORK-STATE.md) acompanham esse código. As [releases oficiais](https://github.com/User-Hell/Contas-Alfa/releases) determinam a versão disponível para instalação.

## Registro anterior à consolidação

<details>
<summary>Registro da Parte 3 anterior à publicação da 0.19.0</summary>

As referências a publicação, branches, acessos, bloqueios e próximas ações abaixo descrevem esse checkpoint.

### Ponto de retomada

| Estado | Versão | versionCode | Referência |
| --- | --- | --- | --- |
| Última release oficial confirmada | 0.18.0 | 30 | Tag `v0.18.0`, commit `1058e32b95df3c8686b8d8bdafb18e9db0364d89` |
| Código em preparação | 0.19.0 | 31 | `wip/parte-3`, revisão técnica deste documento `b00017690dbcbb2ac1627035c417370cd50a024d`, PR #28 |
| Branch padrão | 0.11.0 | Consulte o Gradle dessa revisão | `main`, commit `a3b3c655c974ef08b510b22b77f2a4a15a9f67d3` |

A 0.19.0 está sem release e sem APK oficial publicado. A branch padrão contém o registro do workflow manual. Use a branch de trabalho para continuar o desenvolvimento. Use a tag 0.18.0 para reproduzir a última versão publicada.

### Entregas no código

- **Parte 1.** Orçamento em centavos, distinção entre caixa e previsão, obrigações vinculadas a pagamentos, parciais, quitação e estorno. Disponibilidade sustentável, distribuição do plano, alerta de déficit e contexto do mascote.
- **Parte 2.** Simulador de compras e comparação de condições, conversão em compra real, projeção por competência em 3, 6 e 12 meses e calendário financeiro integrado aos registros.
- **Parte 3.** Fechamento em Histórico com captura manual do plano original, reajustes futuros de fixos e série de valores, backup ZIP com inventário SHA-256 da mídia, restauração de preferências de lembretes e recuperação de importações interrompidas.

### Pendências e desvios

- O fechamento oferece comparação de saldo com o mês imediatamente anterior. O plano original só existe após captura explícita. O resumo mostra totais de obrigações em aberto e vencidas. A inspeção individual continua nas telas de origem.
- O histórico de fixos indica total efetivamente pago no ano e previsão em aberto até dezembro. A previsão tem esse recorte, diferente de um custo anual total projetado. O reajuste pela interface começa no mês seguinte.
- A validação de mídia verifica hashes nos ZIPs novos, dimensões e decodificação das imagens e estrutura dos blocos GIF. A execução dos testes desse fluxo em uma atualização oficial ainda depende da CI. Backups do formato 1 não têm inventário verificável de mídia.
- O filtro do Extrato continua registrado como pendência. A fidelidade visual às referências, o primeiro card, as animações e a acessibilidade precisam de revisão visual em dispositivo. Consulte [INTERFACE.md](INTERFACE.md).
- A revisão geral de leitura das três partes ainda está pendente. A matriz em [REQUISITOS.md](REQUISITOS.md) registra a cobertura inspecionada para retomada.

### Testes e publicação

| Evidência | Resultado |
| --- | --- |
| Gradle local na Parte 3 | 57 testes unitários passaram. O código Android e a suíte instrumentada compilaram. |
| SQLite local | Exercícios do SQL das migrações 10 → 11 e 11 → 12 preservaram registros de exemplo. A prova local em SQLite tem escopo menor que a migração no Android. |
| [CI Android anterior](https://github.com/User-Hell/Contas-Alfa/actions/runs/45957200683) | Compilação e regressão instrumentada em emulador passaram no commit `37fbea8`, usando certificado isolado de teste. |
| [CI após atualizar o workflow](https://github.com/User-Hell/Contas-Alfa/actions/runs/46056598216) | Build e 57 unitários passaram. O emulador encerrou logo ao iniciar em `start-offline-emulator.sh`, antes da instrumentação. O motivo exato do encerramento ainda precisa de diagnóstico. |
| [CI anterior à mudança de uploads](https://github.com/User-Hell/Contas-Alfa/actions/runs/46046254064) | Builds interrompidos no upload por cota de artefatos. A instrumentação foi pulada na tentativa com falha. |
| [Workflow oficial](https://github.com/User-Hell/Contas-Alfa/actions/runs/46047152073) | Os dois segredos de assinatura chegaram vazios. Etapas de upgrade e publicação foram puladas. |

O certificado da chave persistente disponível foi comparado com o APK oficial 0.18.0 com `keytool` e `apksigner`. SHA-256 do certificado: `ebd9917f49d9dec5780d09c083c852f34680fe58034b4e7620942c836970be91`. A atualização oficial 0.18.0 → 0.19.0 e o SHA-256 do asset final permanecem pendentes. O APK anterior deve ser preservado.

### Guia de manutenção

Use [MANUTENCAO.md](MANUTENCAO.md) para reproduzir bugs e desfazer mudanças. O [Mapa](MAPA.md) liga sintomas ao código e aos testes. Os [Tutoriais](TUTORIAIS.md) detalham CI, migração, backup, lembretes e assinatura.

### Próximas etapas

1. Investigar a saída do emulador no novo runner e concluir a regressão no commit candidato.
2. Viabilizar assinatura oficial via Secrets ou pelo fluxo de assinatura local usado na 0.18.0. Os uploads manuais de apoio têm retenção de um dia. A cota de artefatos continua sendo relevante nesse caminho.
3. Validar assinatura, `br.com.contasalfa`, versionCode, atualização com preservação de dados e hash do APK. Depois publicar e verificar a release e seu asset.
4. Realizar a revisão geral em leitura, registrando achados e evidências. Tratar alterações visuais ou no Extrato em etapas autorizadas.

Em toda etapa futura, atualizar este registro com o commit técnico e evidências de teste. Atualizar também arquitetura, inventário visual e matriz quando a mudança afetar seus conteúdos.

### Guias de instalação e custódia

- [Chave de assinatura](CHAVE_DE_ASSINATURA.md) documenta custódia, cópia, Secrets e recuperação. Alias e certificado reconferidos contra a 0.18.0.
- [Atualizar no celular](ATUALIZAR_NO_CELULAR.md) reúne backup, instalação e retorno planejado à 0.18.0.
- [Primeiros 30 minutos](PRIMEIROS_30_MINUTOS.md) orienta o primeiro teste e registra a proposta de separar a chave de debug da assinatura oficial. A proposta segue sem implementação.

### Retenção de artefatos

A regressão Android usa os APKs no próprio runner. Os APKs de apoio são enviados somente por disparo manual. Esses arquivos e o APK verificado que passa entre os jobs da publicação têm retenção de um dia no Actions. A retenção dos assets em Releases é independente.

### Limpeza

O [inventário de limpeza](LIMPEZA.md) registra quais cópias temporárias são descartáveis e por que os arquivos de código, migração e publicação são preservados.

### Publicação sem armazenamento intermediário

O mantenedor informou que cadastrou os dois Secrets e confirmou localmente senha, alias e certificado. O workflow manual **Verificar assinatura** na main confere os valores no Actions sem publicar. O workflow oficial executa build assinado, validação da atualização sobre a 0.18.0, publicação e conferência do asset no mesmo job. Esse fluxo dispensa upload intermediário de APK. A execução dos dois workflows aguarda solicitação explícita.

Na execução 46056598216, o AVD foi criado e o emulador encerrou antes de completar o boot. O log só mostrou o fim do arquivo e não identificou a causa. Primeiro passo proposto: registrar `emulator -accel-check`, acesso ao `/dev/kvm`, memória, imagem instalada e log completo em caso de saída antecipada. Só ajustar GPU ou memória se os diagnósticos indicarem essa causa.

### Diagnóstico de inicialização do emulador

O mantenedor informou que **Verificar assinatura** imprimiu OK. O launcher compartilhado pelo CI Android e pela verificação da release passa a encerrar os daemons Gradle e Kotlin e registrar memória e imagem instalada antes do boot. Se o emulador encerrar, mostra o código de saída, o log completo, a aceleração, as permissões de KVM e os registros disponíveis de OOM. A configuração inicial mantém 2048 MiB e só tenta 1536 MiB se houver indício de pressão de memória. A causa do encerramento da execução anterior continua indeterminada. Sintaxe Bash conferida localmente. Ainda falta rodar a regressão com o diagnóstico novo antes do disparo da release.

### Próxima revisão visual

O [roteiro em INTERFACE.md](INTERFACE.md#roteiro-para-uma-revisão-visual) mapeia os pontos de edição e as verificações em dispositivo. Nesta etapa, a interface foi apenas documentada.

</details>
