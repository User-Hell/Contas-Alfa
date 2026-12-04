# Atualizar o Arcanum no celular

1. No app atualmente instalado, abra **Ajustes → Dados → Exportar ZIP**. Salve o ZIP fora da pasta privada do app. Guarde uma cópia em local privado, com a versão e a data no nome.
2. Confira em [PROGRESSO.md](PROGRESSO.md) qual versão foi confirmada. Baixe o APK correspondente na página de [releases do repositório](https://github.com/User-Hell/Contas-Alfa/releases). A [v0.19.0](https://github.com/User-Hell/Contas-Alfa/releases/tag/v0.19.0) é a versão oficial atual. Baixe `Arcanum.apk` dessa release. Para este asset, o SHA-256 registrado é `4a018acb2376ba2f0977e4f4a13bd2ec8fa39374a128f0fe056dda883771289e`.
3. Abra o APK baixado. Se o Android solicitar autorização para instalar a partir desse navegador ou gerenciador de arquivos, conceda apenas para a instalação do APK oficial. Toque em **Atualizar** e mantenha a instalação atual durante o processo.
4. Abra o app e confira o mês atual e anterior, lançamentos, fixos e faturas pagos, lista de compras, reservas, tema e mascote. Confira as preferências de lembretes. Guarde o backup anterior até concluir essa comparação.

## Se falhar

- **Pacote inválido:** baixe novamente o asset oficial. Se houver SHA-256 registrado, compare o arquivo baixado.
- **Conflito de pacote ou assinatura:** pare, mantenha o app instalado e identifique a origem do APK atual. Informe a mensagem e as duas versões ao mantenedor.
- **Versão antiga:** se o APK tiver versionCode menor, o instalador pode recusar. Siga a seção abaixo.
- **Fechou ou abriu com dados ausentes:** preserve a instalação e o ZIP anterior. Anote a versão, o Android e o que desapareceu. Evite ações de limpeza ou importação com substituição até entender o problema.

## Voltar à versão anterior da instalação

Use o APK oficial anterior à atualização que você fez. O exemplo abaixo considera a passagem de 0.18.0 para 0.19.0.

Antes de atualizar, mantenha um **ZIP exportado pela própria 0.18.0**. Depois de atualizar, o Android geralmente recusa instalar uma versão com versionCode menor por cima. A volta exige reinstalação e **a desinstalação apaga os dados locais**. Um ZIP gerado na versão mais nova pode ser incompatível com a antiga.

Se precisar voltar, primeiro teste em outro Android ou emulador se o APK oficial 0.18.0 abre e restaura uma cópia do backup anterior. Preserve também um ZIP feito na versão nova para recuperação posterior, se ela ainda conseguir exportar. Só depois de confirmar a restauração de teste e aceitar perder as alterações feitas desde o backup antigo, desinstale a versão mais nova, instale a 0.18.0 e importe o ZIP antigo. Confira novamente os dados no celular. Se o backup antigo não existir, preserve a instalação atual e investigue a recuperação antes de desinstalar.
