# Piloto de fichas

A referência é a implementação Android da v0.20.9, commit `3f5dd3bcd75c5a598da703732a3e102b9653fcff`. O job compila primeiro o candidato e depois a mesma infraestrutura de testes com `app/src/main` da referência. As duas instalações usam a chave temporária do runner e o pacote descartável `br.com.contasalfa.cadastros.test`, necessário para o relógio de demonstração. Não instale esses APKs sobre o app oficial.

## Repetir o lote

1. Em um checkout de Contas-Alfa, peça ao Codex para trabalhar em um lote pequeno, com uma decisão central por ficha. Exemplo de pedido — “Compare os pares locais, indique onde o olhar e o toque se perdem, corrija sem mudar callbacks ou dados e entregue uma execução consolidada. Peça revisão independente das imagens e não aprove referências automaticamente.”
2. Use um push consolidado na branch do piloto ou um PR com mudanças nos caminhos do workflow. O disparo manual depende de o workflow existir na branch padrão. A automação não chama IA. Usa minutos do Actions e armazena PNGs opcionais por cinco dias.
3. Em Actions → Piloto visual de fichas, separe a compilação e os testes unitários das interações Compose e da comparação. A cena usa o mesmo emulador API 35, 390 × 844 a 160 dpi, fonte 1, data sintética de 16/12/2026 e instalação limpa para cada fase. O teste de Compras abre o item da lista e o do Extrato abre o lançamento, a edição e a confirmação de exclusão. Meta usa o painel com ID injetado e fatura usa um cartão sintético selecionado. São recortes de componentes e navegação, sem equivalência a uma sessão completa de usuário.
4. Baixe o ZIP opcional em `review/` ou recupere os PNGs dos logs com Python, Pillow e GitHub CLI autenticado. Execute em diretório limpo a partir da raiz. Substitua JOB pelo número do job, diferente do número da execução.

```sh
gh run view --job JOB --log | python3 docs/piloto/recuperar.py
python3 .github/scripts/pilot.py
```

O log expira conforme a política do repositório. Preserve localmente os pares aprovados e os SHAs. Nunca rode o extrator sobre capturas de clientes. Para incluir mais uma rota, use VisualScene e uma função em VisualPortReviewTest ou FinancialScreensTest. Capture após a condição observável de prontidão, inclua o método e o nome do PNG em pilot.sh e ajuste a contagem de cenas e testes. Mantenha o mesmo cenário antes e depois.

## Aprovação

Verifique primeiro se dados, posição de rolagem, tema e estado coincidem. Compare hierarquia, ação principal, leitura de nomes e valores longos, toque, contraste e consequências de ações destrutivas. O piloto verifica programaticamente visibilidade, ação semântica e altura mínima de 48 dp em três controles de produto com as APIs do Compose BOM 2025.12.00. Complete com TalkBack, fonte ampliada, foco, contraste e aparelho físico antes de promover o padrão.

Somente após aprovação humana, copie as cenas escolhidas de `review/after/` para `docs/piloto/aprovadas/` com o mesmo nome. Registre no PR o SHA, a execução, a intenção e quem aprovou. Nunca copie a pasta inteira para resolver um teste vermelho. O comparador informa mudanças contra a versão publicada e bloqueia dimensões diferentes, referência aprovada sem captura ou mais de 0,5% de pixels com variação superior a 12 em algum canal RGB contra a imagem aprovada. A comparação da ficha do extrato ignora os 24 px da barra do Android por causa do relógio do sistema. São limites iniciais de triagem. Examine a região alterada mesmo quando a diferença total é pequena. Não use a porcentagem como nota de design. Uma cena sem referência aprovada aparece como pendente.
