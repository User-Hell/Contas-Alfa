# Atualização local do Arcanum

Somente para o gate de supervisão. Use uma VM Linux descartável, sem aparelhos conectados, sem arquivos pessoais, com KVM, JDK 17, Gradle 8.13, Android SDK 36, build-tools 35.0.0, platform-tools, avdmanager, emulator e imagem Android 35 Google APIs x86_64. Monte a chave oficial PKCS12 fora da cópia limpa do commit selecionado. Injete ARCANUM_KEYSTORE (caminho absoluto) e ARCANUM_KEYSTORE_PASSWORD por um cofre autorizado. Não imprima as variáveis. Se a chave estiver disponível apenas no workflow de publicação, interrompa a assinatura local. A chave de teste não permite atualização.

Na raiz, com o APK original da release pública v0.20.8 fora do checkout, confirme a procedência e o SHA-256 do arquivo. O comando lê o código instalado do manifesto anterior e usa o seguinte apenas para o ensaio. Registre a saída com SHA do commit, versões e hashes. O script usa o Gradle instalado e não chama o workflow.

```bash
bash tools/preparar-candidato-local.sh /entrada/Arcanum.apk
```

Transfira somente os três APKs e os scripts de verificação para a VM de teste ou desmonte os segredos antes de prosseguir. Mantenha o mesmo layout dos caminhos. Confira os hashes novamente. O verificador cria o emulador, preserva uma entrada sintética de R$ 132,44 e o tema na atualização com adb install -r, depois **limpa os dados do pacote no emulador** e roda a suíte. A última string é apenas uma verificação de versão, sem criar tag Git. O script também encerra processos de compilação locais. Não execute em máquina compartilhada.

```bash
set -euo pipefail
unset ARCANUM_KEYSTORE ARCANUM_KEYSTORE_PASSWORD
devices=$(adb devices)
[[ -z "$(printf '%s\n' "$devices" | tail -n +2 | sed '/^$/d')" ]]
export ANDROID_SERIAL=emulator-5554
export RUNNER_TEMP="$(mktemp -d)"
commit=$(git rev-parse HEAD)
bash .github/scripts/verify-release.sh /entrada/Arcanum.apk \
  app/build/outputs/apk/release/app-release.apk \
  app/build/outputs/apk/androidTest/release/app-release-androidTest.apk \
  "v0.20.8-candidato-${commit:0:10}"
```

## Evidência adicional necessária

- Em outro emulador limpo com a versão anterior, crie pela interface cartões, pagamentos e compras fictícias sem método. Exporte o backup, registre valores, preferências e histórico. Atualize com o mesmo candidato usando adb install -r. Confira migração 29 → 30, faturas antigas destravadas, compras antigas sem método e pagamentos preservados. Compare restaurações em instalações descartáveis separadas dos backups anterior e novo, incluindo uma fatura travada no novo.
- Em dois ciclos independentes, registre R$ 500 de pagamento antecipado em fatura aberta de R$ 500. Lance R$ 80 em Cartões em um ciclo e em Compras no outro. Confira total R$ 580, pagos R$ 500, pendentes R$ 80, uma única saída e limite liberado uma única vez. Verifique confirmar valor, travar, encaminhar para a próxima livre, bloquear retroativas e parcelas conflitantes, reabrir sem remanejar.
- Use a navegação real desde Ajustes até Aparência, Carbon e outra paleta, depois Lista e Compras. Confira rascunhos e as duas ações, Pix no histórico, recomposição, lembretes antigos e novos, isolamento da demonstração e uso offline.
- Para a matriz visual, use o pacote descartável de instrumentação com VisualScene e o HTML SHA-256 3b26b34de95876c15db9542bc4d376c526df2912e8242ddfa5938ea49a373125. A cena fixa 16/12/2026 e seleciona 18 na agenda. Nunca injete essa cena no pacote oficial. Registre viewport útil, escala, paleta, período, estado e dados por rota. Compare também estados vazios. O HTML tem valores independentes de consumo de limites e do Extrato. Preserve as contas do aplicativo e discrimine divergências de dados das de aparência. O ensaio de atualização, isoladamente, não comprova paridade visual.
