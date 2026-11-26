# Contas Alfa

Organizador financeiro pessoal para Android. O app guarda lançamentos e limites mensais no Room e a preferência do mascote no DataStore. As funções do app usam apenas armazenamento local.

- **Início** mostra gastos, limite e quanto ainda pode gastar no mês.
- **Lançamentos** permite criar, editar e excluir despesas e entradas.
- **Histórico** permite navegar por mês e consultar categorias e evolução dos gastos.
- **Ajustes** permite editar ou remover o limite do mês atual e ocultar o mascote.

## Montar o APK com a assinatura fixa

Use JDK 17, Gradle 8.13, Android SDK 36 e Build Tools 35.0.0.
Aponte `ARCANUM_KEYSTORE` para o arquivo PKCS12 privado e forneça
`ARCANUM_KEYSTORE_PASSWORD` pelo ambiente do processo. O alias é `arcanum`.
Mantenha o arquivo e a senha fora do Git. Use a mesma chave em debug e release.
O Gradle confere a impressão digital do certificado antes de compilar.

```text
gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

Incremente `versionCode` e `versionName` em `app/build.gradle.kts` para
cada versão publicada. O workflow usa uma chave temporária para testes e não
distribui seus APKs de CI como atualizações do app instalado. A chave fixa
é usada separadamente para assinar o APK entregue.

## Migrar de uma instalação antiga

Antes de desinstalar uma versão antiga com certificado diferente, conecte o
celular ao computador com depuração USB autorizada e execute
`python tools/Migrar-Arcanum.py` com o ADB do Android Platform Tools no PATH.
O utilitário cria e verifica `Arcanum-backup-antigo.zip` sem apagar os dados
do aparelho. Ele só acessa instalações de teste que aceitam `adb run-as`.
Se ele falhar, mantenha a instalação antiga.

Copie o ZIP para uma pasta acessível pelo seletor de arquivos do celular.
Depois de instalar a versão assinada com a chave fixa, use **Ajustes → Dados
→ Importar ZIP**, confira o resumo e restaure. A partir dessa versão,
exporte o ZIP diretamente no app. Ele contém os dados financeiros em texto
legível, então use um destino privado.

## Imagens do Gojo

Coloque as imagens em app/src/main/res/drawable-nodpi/ com os nomes abaixo. Use PNG, WebP ou JPG, uma imagem por nome.

| Nome sem extensão | Expressão |
| --- | --- |
| gojo_confiante | Confiante |
| gojo_serio | Sério |
| gojo_seis_olhos | Seis Olhos |
| gojo_decepcionado | Decepcionado |

Enquanto as imagens estiverem ausentes, o app exibe as falas. A preferência em Ajustes controla a visibilidade do card.
