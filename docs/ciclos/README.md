# Arcanum · ciclos de melhoria

A publicação está suspensa até o aceite técnico final. Base de trabalho 4bcede2, derivada da v0.20.9. Não distribuir versões ou imagens durante os ciclos.

1. Revisão geral de navegação, superfícies, contraste, ações, formulários e estados. Usar dados sintéticos isolados. Conservar a lógica financeira e os dados.
2. Conferir cada destino e fluxo em MATRIZ.md. As 33 rotas vêm do grafo exercitado por RouteGalleryTest. Visual exclusivamente Carbon. caminhos.txt inclui estados, confirmações e alternativas de entrada sem contagem adicional. fluxos.txt conta somente destinos internos com tarefa e composição próprias, inclusive editores em painel. Cadastros com o mesmo assistente e variações de conteúdo contam uma vez. Os fluxos internos estão associados ao destino de entrada. Ampliar o inventário ao encontrar caminhos adicionais, sem renumerar os IDs. Cada linha de criterios.txt corresponde ao número da rodada. Não contar uma compilação como rodada.
3. Registrar em evidencias.txt uma linha por objetivo verificado, com ID, número, resultado, evidência reproduzível e razão, separados por barra vertical. Para itens inaplicáveis explicar por que a operação não existe e conferir o comportamento equivalente. Correção só fica aprovada após revalidação. Novas linhas substituem o resultado, conservando histórico. Executar python3 docs/ciclos/progresso.py e versionar o quadro.
4. Ao terminar, testar a atualização assinada sobre v0.20.9, dados e preferências antes e depois, domínio, interface, telas estreitas, certificado e SHA. Publicar somente após aprovação de todos os critérios. Sem artifacts.

Escopo consolidado de 91 telas (33 rotas + 58 tarefas independentes), 15 rodadas por tela, 1.365 objetivos. Rodadas 1 a 8 de interface e 9 a 15 de funcionamento.
Se um defeito concreto exigir rodada além da 15ª, registrar em extensoes.txt o ID, próximo número sequencial e problema reproduzível. Cada extensão aumenta o denominador apenas da tela afetada.
