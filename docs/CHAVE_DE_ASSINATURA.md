# Chave de assinatura do Arcanum

A custódia é do mantenedor `User-Hell`. `Arcanum-assinatura.p12` é o nome do arquivo PKCS#12. Mantenha suas cópias sob armazenamento privado. Caminhos de ambientes anteriores são históricos.

- Alias: `arcanum`, entrada de chave privada.
- SHA-256 do certificado: `ebd9917f49d9dec5780d09c083c852f34680fe58034b4e7620942c836970be91`.
- O valor acima é a impressão digital pública exigida em `app/build.gradle.kts` e na verificação da assinatura oficial. O SHA-256 do arquivo APK é registrado separadamente em [PROGRESSO.md](PROGRESSO.md). A consolidação conferiu apenas a configuração e os metadados públicos.

## Copiar para seu computador

1. Na Biblioteca pessoal do ChatGPT, localize **Arcanum-assinatura.p12** e use **Baixar**, em um computador sob seu controle.
2. Mova o arquivo para um volume criptografado fora da pasta do Git. Faça uma segunda cópia em outro meio criptografado. Guarde a senha em um gerenciador de senhas e confirme que consegue recuperá-la.
3. No volume seguro, rode `keytool -list -v -storetype PKCS12 -alias arcanum -keystore Arcanum-assinatura.p12`. Digite a senha no prompt e compare o SHA-256 com o deste documento. Faça a verificação nas duas cópias.
4. Depois de verificar as cópias, retire o arquivo de Downloads e limpe a Lixeira se ele passou por ali. A cópia de trabalho pode desaparecer ao encerrar a sessão. A Biblioteca serve para baixar o arquivo e as cópias criptografadas servem para recuperação.

O ZIP exportado pelo Arcanum contém dados do aplicativo. A custódia da chave é um processo separado.

## Cadastrar os dois Secrets

Instale GitHub CLI no computador e entre com a conta administradora usando `gh auth login --hostname github.com --web`. Abra o terminal na pasta segura com o PKCS#12. Use uma destas opções para enviar o Base64 diretamente ao Secret sem exibi-lo ou criar arquivo intermediário.

**Linux (Bash)**

```bash
set -o pipefail
base64 -w 0 Arcanum-assinatura.p12 | gh secret set ARCANUM_P12_BASE64 -R User-Hell/Contas-Alfa
```

**Windows (PowerShell)**

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path '.\Arcanum-assinatura.p12').Path)) | gh secret set ARCANUM_P12_BASE64 -R User-Hell/Contas-Alfa
```

Se o primeiro comando terminar sem erro, execute `gh secret set ARCANUM_KEYSTORE_PASSWORD -R User-Hell/Contas-Alfa` e digite a senha do PKCS#12 no prompt. Confirme os dois nomes com `gh secret list -R User-Hell/Contas-Alfa` ou em **Settings → Secrets and variables → Actions → Repository secrets**. Isso confirma o cadastro. A verificação dos valores ocorre no build assinado.

Base64 é uma codificação reversível. Mantenha a chave, o Base64 e a senha fora do código, dos logs, de mensagens e de anexos do GitHub. Consulte a [documentação do GitHub Actions](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets?tool=cli).

## Se perder a chave

O APK publicado contém o certificado público. A chave privada só pode ser recuperada de uma cópia válida e da senha. Com a chave perdida, o fluxo atual de APK direto perde a capacidade de atualizar a instalação existente com a mesma identidade de assinatura. Preserve o app instalado e exporte os dados. Uma edição com nova assinatura exigiria planejar uma migração explícita de dados e testar a restauração. Verifique as cópias antes de precisar delas. Consulte a [documentação de assinatura Android](https://developer.android.com/studio/publish/app-signing).
