# Primeiros 30 minutos com o Arcanum

O tempo começa depois de baixar as ferramentas. A primeira sincronização pode levar mais tempo por causa do SDK, das dependências e do modelo OCR.

## 0–10 min · Acesso e ferramentas

1. Confirme que sua conta tem acesso ao repositório privado `User-Hell/Contas-Alfa`.
2. Instale Git e Android Studio. No SDK Manager, instale Android SDK 36. Use Java 17 e Gradle 8.13. Confira no terminal com `java -version` e `gradle --version`. O checkout atual usa o comando `gradle`.
3. No Android Studio, use **Get from VCS** para clonar. No terminal da pasta clonada, rode `git switch redesign/arcanum` e `git status --short --branch`. Para uma experiência descartável, abra uma branch própria, por exemplo `git switch -c estudo/primeiro-teste`. Para uma retomada autorizada da G1, confira antes o [estado operacional](WORK-STATE.md).

## 10–20 min · Assinatura exigida hoje

O Gradle atual configura o PKCS#12 oficial até para testes unitários locais. Se você for o custodiante da chave e tiver acesso ao PKCS#12 e à senha, configure as variáveis na mesma sessão em que vai chamar o Gradle. Use caminho absoluto fora do repositório.

**Linux (Bash)**

```bash
export ARCANUM_KEYSTORE="/caminho/seguro/Arcanum-assinatura.p12"
read -rsp 'Senha do PKCS#12: ' ARCANUM_KEYSTORE_PASSWORD
printf '\n'
export ARCANUM_KEYSTORE_PASSWORD
```

**Windows (PowerShell 7+)**

```powershell
$env:ARCANUM_KEYSTORE = 'C:\caminho\seguro\Arcanum-assinatura.p12'
$env:ARCANUM_KEYSTORE_PASSWORD = Read-Host 'Senha do PKCS#12' -MaskInput
```

Sem a chave oficial, a alternativa atual é pedir a execução no CI, que usa uma chave de teste isolada, e conferir o resultado de `testDebugUnitTest`. A proposta de depuração local está mais abaixo.

## 20–30 min · Primeiro teste

Na raiz do repositório, rode:

```sh
gradle :app:testDebugUnitTest --tests "*MoneyTest"
```

Confira `BUILD SUCCESSFUL` e o relatório HTML em `app/build/reports/tests/testDebugUnitTest/index.html`. Ele deve listar `MoneyTest` e os casos executados. Se pedir a chave novamente, confira se você chamou o Gradle no mesmo terminal em que preparou as variáveis. Se falhar antes de executar testes, registre o primeiro erro do build. Feche o terminal ao terminar para descartar as variáveis da sessão.

## Glossário

| Termo | Significado |
| --- | --- |
| Branch e commit | Uma linha de trabalho e um ponto específico de seu histórico. |
| Gradle, JDK e SDK | Ferramenta de build, ambiente Java e ferramentas Android. |
| Teste unitário e instrumentado | O primeiro roda na JVM. O segundo usa um Android real ou emulado. |
| Room e migração | Camada do banco e transformação versionada da estrutura existente. |
| APK, versionName e versionCode | Instalador, versão exibida e número que o Android usa para ordenar atualizações. |
| PKCS#12, alias e certificado | Arquivo de chaves, nome da entrada e identidade pública da assinatura. |
| CI, artefato e release | Validação automatizada, arquivo temporário de uma execução e entrega publicada. |

## Proposta futura · Chave descartável para depuração

Configurar uma chave local padrão do Android Studio para `debug` e manter a chave oficial somente em `release`. Resolver as credenciais oficiais apenas quando a tarefa de release precisar delas. Usar `applicationIdSuffix = ".debug"` para instalar a depuração ao lado do Arcanum oficial, com banco e configurações separados. O teste de atualização oficial deve continuar usando a mesma assinatura e o mesmo applicationId da versão anterior.

Critérios de aceite: `testDebugUnitTest` e `assembleDebug` funcionam sem as variáveis oficiais, debug e release coexistem e `assembleRelease` rejeita credenciais ausentes ou certificado divergente. Revisar instrumentação e scripts que usam o identificador fixo. **Proposta documentada e ainda não implementada.**
