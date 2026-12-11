# Schemas Room

O esquema registrado pelo aplicativo é 28. O código versionado e as migrações em `ContasAlfaDatabase.kt`, registradas em `ContasAlfaApplication.kt`, determinam o contrato de persistência. As exportações do compilador ficam em [app/schemas](../app/schemas/br.com.contasalfa.data.ContasAlfaDatabase).

## Proveniência

Antes da recuperação havia JSONs das versões 9–15 no Git. O histórico de alterações de `app/schemas` na branch até `f47e87d` termina em `634f598a` (v15). O módulo continuou configurado para exportar schema, mas os resultados 16–26 ficaram fora dos commits. A causa operacional exata da omissão durante as entregas anteriores não está comprovada.

Cada versão recuperada saiu de um checkout isolado do commit da tabela pelo Room KSP. A versão 26 foi reproduzida do checkpoint documental `f47e87d`, com o mesmo código funcional validado em `a3f1e78`. Os onze jobs passaram em [47376387306](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306). A execução está isolada em `maintenance/room-schema-recovery`. Os JSONs foram recuperados em bytes a partir dos logs e conferidos quanto ao número da versão, formato, hash de identidade Room e SHA-256 antes de entrar na branch.

| Room | Checkpoint | Job | SHA-256 do JSON |
|---:|---|---|---|
| 16 | [`9e6b192a`](https://github.com/User-Hell/Contas-Alfa/commit/9e6b192a9fb9923c71361e11027377389ffc2be8) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490573) | `ed1cdada27232102979dcc167d616ad85a27e6bdb592652eb2e514bcc043b9c0` |
| 17 | [`3d5477bd`](https://github.com/User-Hell/Contas-Alfa/commit/3d5477bdff0a1a8caca982126b10e8df19c16faa) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490551) | `33361603c06eabb0f3ca22125c9998c25c11254c470e0b31d3bf19effcc0fd3d` |
| 18 | [`4a9e42ef`](https://github.com/User-Hell/Contas-Alfa/commit/4a9e42ef28913dec73019e4317dcdfc364fc3d3e) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490340) | `c07fadac3ba8a82a6223a0d7d772ded7824a91a704e33a7447f4a69236dac268` |
| 19 | [`1050cc06`](https://github.com/User-Hell/Contas-Alfa/commit/1050cc06abc1a9a39356635d5cf73877b19beda1) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490346) | `9257d9e6f301311a9375a74ae129f4ca80197f8e4f1fe5265a0fa4ffbfaa22dd` |
| 20 | [`ad89e421`](https://github.com/User-Hell/Contas-Alfa/commit/ad89e421a3535682d063e6604157718ae407c992) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490433) | `87e8d233cba0f790fcd288c5276cb5383e56985c6ea8b1f9870ce466ca1a8164` |
| 21 | [`c2e72d3f`](https://github.com/User-Hell/Contas-Alfa/commit/c2e72d3f9afefdd6b866ed4147fe19f9cb4bfad2) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490616) | `9f909175262add4504ad918893cbd7860a9a926e049d859a22418a319c53a275` |
| 22 | [`e7f6045c`](https://github.com/User-Hell/Contas-Alfa/commit/e7f6045cb9176ed36bc140f21f7fbca14b97cba7) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490393) | `188228fee328f4a83d6c2da5cfe0907a32224a99744628391b0b866cb025dfbc` |
| 23 | [`aff6ee18`](https://github.com/User-Hell/Contas-Alfa/commit/aff6ee18e2fd6572fc7058d280ff5f8db1cfd0f4) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490476) | `5c7376cfa5f9044a2536b4e55e5cd550891d7020041dfabcbd2c609ed66fff74` |
| 24 | [`3ef1e2e9`](https://github.com/User-Hell/Contas-Alfa/commit/3ef1e2e9e887b28913e0f87efe878c0e13c133bd) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490578) | `0af87337dcc562279afb48ebb0b98453a865d4d6a539d2e45fb1a08ce3a1c12e` |
| 25 | [`3a7eecd4`](https://github.com/User-Hell/Contas-Alfa/commit/3a7eecd4f2472dfc0444e66f67e35c6e537f5372) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192489880) | `3fb7c2dc94d7db28c9a763128512f017c75ee7195938a6e39d8904ef92b00f1e` |
| 26 | [`f47e87d1`](https://github.com/User-Hell/Contas-Alfa/commit/f47e87d11dc443a7c8a26fdab465d7acfedbe9f5) | [KSP](https://github.com/User-Hell/Contas-Alfa/actions/runs/47376387306/job/145192490394) | `7178df21774cf5c919745395ef6318dc0537be5a5c2e1f8827471ec34588649c` |

A recuperação se limita a 16–26. O Git ainda não contém JSONs exportados de 1–8. O [CI do checkpoint funcional](https://github.com/User-Hell/Contas-Alfa/actions/runs/47263174236) já exercitou os casos de migração existentes, inclusive os bancos legados de versões 4 e 9. O job KSP valida a geração dos JSONs. A cobertura de cada origem legada depende dos seus próprios testes de migração.

## Schema 27 de Fixos

O schema 27 foi exportado no [CI dirigido 47409980076](https://github.com/User-Hell/Contas-Alfa/actions/runs/47409980076) e versionado junto com as alterações de `b6aeaf1`. O workflow técnico ficou na branch `maintenance/fixos-room27`. SHA-256 do JSON: `25bd9f94322be6536de7274f2c0b2139117ab353df05fce424b09834d5756670`.

A migração 26→27 adiciona colunas opcionais a `fixed_items`, `obligation_payments` e `fixed_amount_revisions`. O JSON no Git coincide com o exportado pelo compilador. Uma execução em SQLite criou o esquema 26, aplicou o SQL da migração e comparou o formato das 27 tabelas com o esquema 27, preservando os registros de recorrência, baixa e reajuste sem preencher os novos campos. No Android, os fixtures de migração percorrem de 4 e 9 até 27 e a regressão de backup confirma a restauração das novas ocorrências.

## Schema 28 da Reserva

A exportação do KSP saiu do [CI 47435730705](https://github.com/User-Hell/Contas-Alfa/actions/runs/47435730705/job/145400268067) na branch `maintenance/reserva-room28`. SHA-256 do arquivo: `e72241358466e7476e18b4600de4d43068874c60d9eca7d5feb6d0724609d5a9`. A migração 27→28 apenas cria `reserve_cost_history`. A verificação SQLite aplicou o SQL ao schema 27, preservou a conta e o movimento de exemplo e conferiu as tabelas com o JSON exportado. A instrumentação do checkpoint testa o caminho de migração e a restauração e mesclagem repetida das confirmações.

## Schema 29 de Cartões

O commit `3700952` versionou o JSON e registrou a migração 28→29. A mudança acrescenta `idealUsagePercent` como inteiro opcional em `bank_cards`. A verificação local em SQLite conferiu as colunas contra o JSON e preservou um cartão anterior com o novo campo vazio. O [CI 48715191714](https://github.com/User-Hell/Contas-Alfa/actions/runs/48715191714) aprovou os testes de migração legada e o teste de preservação da preferência no backup, inclusive quando ela está ausente em arquivos anteriores.

## Quando o esquema mudar

1. Gere no checkout que contém as entidades e migrações correspondentes. Use JDK 17, Gradle 8.13 e SDK 36, conforme o projeto. A assinatura temporária é exclusiva do CI. Para preparação local autorizada, consulte [Primeiros 30 minutos](PRIMEIROS_30_MINUTOS.md).
2. Execute `gradle :app:kspDebugKotlin -x :app:prepareReceiptModel`. Confira a versão, o diff e o hash de identidade no JSON. Inclua o JSON exportado junto com a mudança de schema.
3. Verifique o registro da migração e execute o caso Android de atualização com dados representativos. Para reconstruir uma exportação antiga, repita o procedimento no checkpoint original e guarde o commit e a evidência. Preserve os JSONs históricos.
