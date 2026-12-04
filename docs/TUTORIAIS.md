# Tutoriais de manutenção

## 1. Diagnosticar um build ou teste com falha

Abra **GitHub → Actions → execução → job**. Confira versão, branch e commit. Abra a primeira etapa vermelha e procure a primeira mensagem concreta de falha, como o nome do teste, `Failed to CreateArtifact` ou a saída do emulador antes de iniciar. Anote o link da execução.

| O que o log diz | O que conferir |
| --- | --- |
| `BUILD SUCCESSFUL` seguido de falha no upload | Gradle terminou. A etapa que falhou foi a transferência de artefatos. O workflow da G1 instala os APKs no mesmo runner e registra a saída da instrumentação. |
| `kill: … No such process` em `start-offline-emulator.sh` | O processo do emulador já tinha encerrado. Confira o começo e o fim de `emulator.log`, configuração do SDK, aceleração KVM e saída do processo. A mensagem do `kill` é consequência. |
| `Run instrumented tests` pulado ou sem linha `OK (… tests)` | Registre a instrumentação como pendente. Use a saída de `am instrument` para identificar a classe que falhou. |
| Segredos vazios em `Publicar APK oficial` | A etapa de assinatura interrompeu o workflow. Os segredos do repositório são `ARCANUM_P12_BASE64` e `ARCANUM_KEYSTORE_PASSWORD`. Nunca imprima os valores nos logs. |

### Testar apenas o necessário

Na raiz do projeto, com Java 17, Gradle 8.13 e Android SDK 36, rode `gradle :app:testDebugUnitTest --tests '*PurchaseSimulationTest'`. Troque o nome da classe conforme o [Mapa](MAPA.md). Para toda a suíte unitária use `gradle :app:testDebugUnitTest`.

O Gradle exige um PKCS#12 e a senha mesmo ao configurar o build de depuração. Localmente, use a chave oficial apenas se for o mantenedor autorizado. A alternativa para quem está começando é usar o workflow de CI, que gera a chave isolada dentro do GitHub Actions. A opção `arcanum.ciTestSigning` é restrita a esse ambiente.

Para testar o Android, inicie um emulador de teste no Android Studio, confira `adb devices` e rode `gradle :app:connectedDebugAndroidTest` com a configuração de assinatura apropriada. Para uma classe, acrescente `-Pandroid.testInstrumentationRunnerArguments.class=NOME_COMPLETO_DA_CLASSE`. Confira o pacote no topo do arquivo. Esse comando exige um Android conectado. A compilação de `androidTest` sozinha só verifica que o código do teste compila.

## 2. Investigar falha de migração Room

1. Separe dois APKs com a mesma assinatura, a versão que criou o banco e a versão candidata com versionCode maior. Use um emulador dedicado. Instale a anterior e crie um lançamento fictício, um fixo pago e uma preferência visual.
2. Instale a candidata por cima com `adb install -r candidata.apk`. Abra o app. Verifique se os valores, os pagamentos e a preferência sobreviveram.
3. Se o app fechar, rode `adb logcat -d -s AndroidRuntime` e procure a exceção do Room. Compare o esquema anterior e o novo em `app/schemas/`. Para recuperar ou exportar JSONs com o compilador, siga [Schemas Room](ROOM-SCHEMAS.md). Em `ContasAlfaDatabase.kt`, verifique o número, o SQL da migração e a presença dela no registro em `ContasAlfaApplication.kt`.
4. Se houver divergência de schema, compare tipo, nulabilidade, chave primária, índices e valores padrão esperados. Adicione um teste com um banco da versão anterior e confirme valores e vínculos após a migração. `PlanningMigrationTest.kt` e `MonthlyClosingStorageTest.kt` são pontos de partida.

Desinstalar, limpar os dados ou usar migração destrutiva remove a condição inicial que o teste precisa preservar. Faça esses procedimentos só em emuladores descartáveis quando o próprio teste exigir estado limpo.

## 3. Reproduzir problema de backup ou lembrete

1. Em um emulador, crie um cartão, um fixo parcialmente pago, um item de lista, uma cor personalizada e uma imagem ou GIF. Ajuste a antecedência de um vencimento. Exporte em **Ajustes → Dados → Exportar ZIP**.
2. Examine o arquivo com `unzip -t backup.zip`. Em um backup novo, `arcanum.json` declara formato, esquema, tabelas, preferências e inventário de mídia. Arquivos antigos podem usar formato 1 e não têm inventário.
3. Importe em um segundo emulador de teste. Use **Mesclar** para verificar preservação do que já existe. Teste **Substituir tudo** apenas em dados descartáveis. Verifique valores, vínculo de pagamentos, imagem e antecedência.
4. Tente ler uma cópia incompleta e confirme que os dados atuais permanecem. Para a recuperação após interrupção, use `BackupRegressionTest.kt` e verifique o marcador de confirmação e o arquivo de recuperação em `BackupRepository.kt`.
5. Para lembretes, use dois itens equivalentes, um em aberto e um quitado. Verifique permissão de notificações, dias de antecedência, estado restaurado e execução do WorkManager. Confirme que o aberto recebe o aviso quando elegível, o quitado fica fora e uma segunda avaliação no mesmo período não duplica o aviso.

## 4. Diagnosticar assinatura e preparar uma publicação

No Android SDK Build Tools, use `apksigner verify --print-certs anterior.apk` e repita para a candidata. Compare a linha do SHA-256 do **certificado**. Use `aapt dump badging candidata.apk` para conferir applicationId, versionName e versionCode. Use `sha256sum candidata.apk` para o digest do **arquivo**. Esses hashes têm finalidades diferentes.

- Certificado diferente ou `INSTALL_FAILED_UPDATE_INCOMPATIBLE`: confira a origem do APK instalado e a chave oficial. Preserve os dados do aparelho.
- `INSTALL_FAILED_VERSION_DOWNGRADE`: confira se o versionCode candidato é maior que o instalado.
- Chave não encontrada ou senha inválida: confira caminho, arquivo PKCS#12 e a senha fora do código. O alias esperado é `arcanum`.
- Workflow oficial: a etapa `verify-release.sh` instala a release anterior, semeia dados de teste, instala a candidata por cima e executa a regressão. Esse script limpa os dados de teste depois da prova de atualização, por isso deve rodar em emulador dedicado.
- Só publique após a validação. O processo registra tag e anexa `Arcanum.apk` e confere o hash do asset. Confira o estado mais recente em [Progresso](PROGRESSO.md) antes de disparar qualquer workflow.

## 5. Registre o que mudou

Inclua no relato final o cenário inicial, o resultado esperado, o observado, a menor alteração aplicada, os comandos ou links dos testes e o que ficou pendente. Siga a [rotina documental](MANUTENCAO.md#rotina-ao-encerrar-um-bloco) e atualize os documentos afetados. Para desfazer uma correção já enviada, use o procedimento no [Guia de manutenção](MANUTENCAO.md).
