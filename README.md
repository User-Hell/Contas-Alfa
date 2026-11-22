# Contas Alfa

Organizador financeiro pessoal para Android. O app guarda lançamentos e limites mensais no Room e a preferência do mascote no DataStore. As funções do app usam apenas armazenamento local.

- **Início** mostra gastos, limite e quanto ainda pode gastar no mês.
- **Lançamentos** permite criar, editar e excluir despesas e entradas.
- **Histórico** permite navegar por mês e consultar categorias e evolução dos gastos.
- **Ajustes** permite editar ou remover o limite do mês atual e ocultar o mascote.

## Montar o APK de teste

Use JDK 17, Gradle 8.13 e Android SDK com a plataforma 36 e Build Tools 35.0.0. Abra a pasta no Android Studio ou configure ANDROID_HOME e rode:

```powershell
gradle :app:testDebugUnitTest :app:assembleDebug
```

O APK local sai em app/build/outputs/apk/debug/app-debug.apk. No GitHub, o workflow **Android APK** publica o arquivo no artefato **ContasAlfa-debug** após uma execução bem-sucedida. É um APK de teste. Para instalar atualizações sobre ele e preservar os dados do app, assine as próximas versões com a mesma chave.

## Imagens do Gojo

Coloque as imagens em app/src/main/res/drawable-nodpi/ com os nomes abaixo. Use PNG, WebP ou JPG, uma imagem por nome.

| Nome sem extensão | Expressão |
| --- | --- |
| gojo_confiante | Confiante |
| gojo_serio | Sério |
| gojo_seis_olhos | Seis Olhos |
| gojo_decepcionado | Decepcionado |

Enquanto as imagens estiverem ausentes, o app exibe as falas. A preferência em Ajustes controla a visibilidade do card.
