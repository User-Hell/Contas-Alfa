# Arcanum · ciclos de melhoria

A publicação está suspensa até o aceite técnico final. Base de trabalho 4bcede2, derivada da v0.20.9. Não distribuir versões ou imagens durante os ciclos.

1. Revisão geral de navegação, superfícies, contraste, ações, formulários e estados. Usar dados sintéticos isolados. Conservar a lógica financeira e os dados.
2. Conferir cada destino e fluxo em MATRIZ.md. As 33 rotas vêm do grafo exercitado por RouteGalleryTest. Visual de inicialização do app, sem selecionar paleta. caminhos.txt é o mapa de acesso. fluxos.txt lista as telas internas. etapas.txt detalha os 17 cadastros, incluindo ramos condicionais, revisão e confirmação de sucesso. A primeira pergunta ocupa o ID do formulário. paineis.txt acrescenta confirmações, diálogos e edições. Não multiplicar por tema. Os fluxos internos estão associados ao destino de entrada. Ampliar o inventário ao encontrar caminhos adicionais, sem renumerar os IDs. Cada linha de criterios.txt corresponde ao número da rodada. Não contar uma compilação como rodada.
3. Registrar em evidencias.txt uma linha por objetivo verificado, com ID, número, resultado, evidência reproduzível e razão, separados por barra vertical. Para itens inaplicáveis explicar por que a operação não existe e conferir o comportamento equivalente. Correção só fica aprovada após revalidação. Novas linhas substituem o resultado, conservando histórico. Executar python3 docs/ciclos/progresso.py e versionar o quadro.
4. Ao terminar, testar a atualização assinada sobre v0.20.9, dados e preferências antes e depois, domínio, interface, telas estreitas, certificado e SHA. Publicar somente após aprovação de todos os critérios. Sem artifacts.

Inventário de 267 unidades, incluindo cada etapa efetiva, edição e diálogo. Mínimo de 15 rodadas por unidade, 4.005 objetivos. Rodadas 1 a 8 de interface e 9 a 15 de funcionamento.
Se um defeito concreto exigir rodada além da 15ª, registrar em extensoes.txt o ID, próximo número sequencial e problema reproduzível. Cada extensão aumenta o denominador apenas da tela afetada.
