# Fichas do Arcanum · avaliação do piloto

[Execução 52062445800](https://github.com/User-Hell/Contas-Alfa/actions/runs/52062445800) · [Código testado](https://github.com/User-Hell/Contas-Alfa/commit/0838465d1bcaf0809f97664e7b3fd9c98dc5361e) · [Repetir o lote](README.md)

Capturas Android do mesmo emulador e das mesmas cenas fictícias, à esquerda a v0.20.9 e à direita o piloto. As imagens documentam o resultado e aguardam avaliação estética. Nenhuma foi adotada automaticamente como referência.

## Produto · Linha

O preço e a ação de compra aparecem juntos. A foto ausente ocupa uma linha. O nome e a categoria aparecem uma vez. Prioridade continua independente porque é um módulo reorganizável.

| v0.20.9 | Piloto |
|---|---|
| ![Antes — Produto · Linha](pares/before/19-r5-produto.png) | ![Depois — Produto · Linha](pares/after/19-r5-produto.png) |

## Produto · Carbon

O cabeçalho acompanha o fundo escuro. A mudança de situação ganhou contraste e a compra tem uma ação própria.

| v0.20.9 | Piloto |
|---|---|
| ![Antes — Produto · Carbon](pares/before/23-carbon-produto.png) | ![Depois — Produto · Carbon](pares/after/23-carbon-produto.png) |

## Produto · nome longo

As quatro linhas preservam o nome integral. Editar permanece no alto e o preço fica fora da coluna estreita.

| v0.20.9 | Piloto |
|---|---|
| ![Antes — Produto · nome longo](pares/before/produto-longo.png) | ![Depois — Produto · nome longo](pares/after/produto-longo.png) |

## Meta

O cabeçalho com seletor de mês foi mantido. O segundo botão de voltar saiu e as opções ficam junto da meta. Saldo, alvo, progresso e ações têm linhas próprias.

| v0.20.9 | Piloto |
|---|---|
| ![Antes — Meta](pares/before/meta.png) | ![Depois — Meta](pares/after/meta.png) |

## Cartão e fatura

A seleção de cartões continua no topo. As datas precedem a gestão da fatura e o limite utilizado permanece abaixo, acessível pela rolagem.

| v0.20.9 | Piloto |
|---|---|
| ![Antes — Cartão e fatura](pares/before/fatura.png) | ![Depois — Cartão e fatura](pares/after/fatura.png) |

## Lançamento no extrato

O sinal ajuda a identificar a saída sem depender de cor. Categoria e data dão contexto antes da edição. A exclusão está sinalizada em vermelho.

| v0.20.9 | Piloto |
|---|---|
| ![Antes — Lançamento no extrato](pares/before/rev2-extrato-ficha.png) | ![Depois — Lançamento no extrato](pares/after/rev2-extrato-ficha.png) |

## Evidência e limites

A primeira revisão independente apontou a duplicação do cabeçalho de meta, o corte do botão da fatura e a seleção pouco distinta em Carbon. A execução final confirmou os ajustes. Passaram os testes unitários do candidato, quatro cenários Compose em cada versão e seis testes adicionais do candidato, incluindo remoção de foto, carrinho após recriação, simulação, revisão sem lançamento e fechamento e reabertura sem pagamento.

O APK descartável foi instalado no emulador pelo job e não foi distribuído. A comparação não cobre todas as paletas, aparelhos, tamanhos de fonte, combinações de módulos, TalkBack nem o fluxo integral desde a entrada para meta e fatura. A revisão não substitui a suíte de lançamento. Próximos lotes sugeridos — estados com foto e compra concluída, faturas parciais e atrasadas, metas pausadas e valores grandes, depois listas e formulários.
