# Revisão de arquivos para limpeza

Revisão de 27/11/2026. Base remota: `492be998c83fb627409e41dfbdacf1d9e5eb637d` na branch `wip/parte-3`. O inventário remoto consultado é o diff do PR #28. O inventário local cobre os arquivos de apoio da sessão.

| Grupo | Decisão | Motivo |
| --- | --- | --- |
| `app/`, testes, schemas Room e licenças | Preservar | São fontes da compilação, validação ou migração. |
| `.github/releases/`, scripts de release, notas de versões | Preservar | Registram o processo de verificação e assinatura das versões anteriores. |
| Workflows, documentação e scripts de migração | Preservar | São código operacional ou referência de manutenção. |
| Cópias oficiais, chave, entradas de assinatura e logs de validação | Preservar | São evidência ou insumos. A chave continua fora do Git. |
| Quatro ZIPs locais listados abaixo | Descartar os ZIPs e manter os arquivos extraídos | Cada ZIP contém um único arquivo que já existe extraído, com o mesmo tamanho e CRC. Antes da exclusão, comparar também o SHA-256. |

## Arquivos locais selecionados

Caminhos relativos ao diretório `arcanum-validation/` da sessão.

- `ci-15152891721.zip`
- `ci-15153216011.zip`
- `ci-15153960983.zip`
- `ci-15154225603.zip`

Total candidato: 158.864.487 bytes, cerca de 151,5 MiB. A limpeza destas duplicatas libera espaço na sessão. A cota do Actions é independente. A revisão não identificou arquivos rastreados no diff com evidência suficiente para remoção.
