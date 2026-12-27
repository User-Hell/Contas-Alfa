# Preview Arcanum · ações por contexto

[Execução 52176344651](https://github.com/User-Hell/Contas-Alfa/actions/runs/52176344651) · [código 0cda7cf](https://github.com/User-Hell/Contas-Alfa/commit/0cda7cf13f74907a85ed9613931cbe5d493348e5) · base 7671750

O teste abriu o formulário de cartão e fechou sem gravar. Verificou a ação acima do seletor e a altura mínima de 48 dp. A barra flutuante conserva o formato escolhido pelo usuário. A área de navegação agora termina acima dela. O teste no Calendário mediu esse limite antes e depois de selecionar o dia 18.

Passaram testes unitários, 11 cenários Compose em cada versão e mais seis testes no candidato. As 44 capturas foram feitas com dados sintéticos no pacote de instrumentação, em Android 15, 390 × 844 mdpi. Abaixo estão sete pares. O teste de Planejar também exerceu fonte a 140%. A checagem não cobre todas as combinações de módulos, aparelhos e escalas. Em Metas, o título superior ainda tem contraste baixo na cena escura. A imagem de Cartões usa uma carteira sintética com o cartão selecionado. O Calendário e o Extrato usam a navegação do app.

## Cartões · criação junto ao título da carteira

| Antes | Preview |
|---|---|
| ![Antes](before/fatura.png) | ![Depois](after/fatura.png) |

## Extrato · filtros e lançamento alinhados

| Antes | Preview |
|---|---|
| ![Antes](before/rev2-extrato-navegacao.png) | ![Depois](after/rev2-extrato-navegacao.png) |

## Planejar · ajuste principal sem repetição

| Antes | Preview |
|---|---|
| ![Antes](before/16-r5-planejar.png) | ![Depois](after/16-r5-planejar.png) |

## Calendário · organização no cabeçalho e área reservada para a barra

| Antes | Preview |
|---|---|
| ![Antes](before/calendario.png) | ![Depois](after/calendario.png) |

## Metas · criação identificada e histórico agrupado

| Antes | Preview |
|---|---|
| ![Antes](before/17-r5-metas.png) | ![Depois](after/17-r5-metas.png) |

## Ajustes · busca acima das opções

| Antes | Preview |
|---|---|
| ![Antes](before/rev2-ajustes.png) | ![Depois](after/rev2-ajustes.png) |

## Compras · criação ao lado do compartilhamento

| Antes | Preview |
|---|---|
| ![Antes](before/21-carbon-compras.png) | ![Depois](after/21-carbon-compras.png) |

## Instalação isolada

[Baixar Preview-Arcanum.apk](https://github.com/User-Hell/Contas-Alfa/releases/download/preview-arcanum-ui-01/Preview-Arcanum.apk) · [Pré-release](https://github.com/User-Hell/Contas-Alfa/releases/tag/preview-arcanum-ui-01)

O job 161345756282 verificou o nome Preview Arcanum, o pacote `br.com.contasalfa.preview`, a assinatura temporária, instalação e abertura da atividade principal. O APK foi baixado de volta e conferido. Em caso de conflito com um Preview antigo, preserve os dados do Preview antes de removê-lo. Não desinstale o app oficial.

- SHA-256 do APK `220bf7d357cdc1f06a88e9560eed8d44d2227fee3c0432489d1b2c4f952d4bc4`
- SHA-256 do certificado de teste `a50bf569eaa3610e68eaa95a0bf3760b1a92df5ebb3edc92b4877d7188c9efca`
